package me.gamingto12.hexalon.link;

import java.io.IOException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.IntSupplier;

import org.slf4j.Logger;

import discord4j.common.util.Snowflake;
import me.gamingto12.api.event.AccountLinkedEvent;
import me.gamingto12.api.event.AccountUnlinkedEvent;
import me.gamingto12.api.event.EventBus;
import me.gamingto12.api.link.AccountLinks;
import me.gamingto12.api.link.LinkedAccount;

/**
 * Links Minecraft accounts to Discord accounts.
 *
 * <p>The flow: a player runs {@code /link} in game and gets a short one-time code; they then run {@code /link <code>} in
 * Discord. Only someone who can do both can complete a link, so nobody can claim another player's account. Codes
 * expire, can be used once, and a Discord user who keeps guessing wrong is locked out for a while.
 */
public final class LinkService implements AccountLinks
{
    /** No 0/O, 1/I/L: codes get read off a screen and typed. */
    private static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 6;
    private static final int MAX_FAILURES = 5;
    private static final long FAILURE_WINDOW_MILLIS = TimeUnit.MINUTES.toMillis(10);

    public enum Result
    {
        LINKED,
        /** Unknown, expired or already used code. */
        INVALID_CODE,
        /** That Discord user already has a linked account. */
        DISCORD_ALREADY_LINKED,
        /** Too many wrong codes recently. */
        LOCKED_OUT
    }

    /** @param account the new link, only present for {@link Result#LINKED} */
    public record Completion(Result result, Optional<LinkedAccount> account)
    {
    }

    private record Pending(UUID minecraftId, long expiresAt)
    {
    }

    private static final class Failures
    {
        int count;
        long windowStart;
    }

    private final Logger logger;
    private final LinkStore store;
    private final EventBus events;
    private final IntSupplier codeMinutes;
    private final SecureRandom random = new SecureRandom();

    private final Map<UUID, LinkedAccount> byMinecraft = new ConcurrentHashMap<>();
    private final Map<Snowflake, LinkedAccount> byDiscord = new ConcurrentHashMap<>();
    private final Map<String, Pending> codes = new HashMap<>();
    private final Map<Snowflake, Failures> failures = new HashMap<>();
    private final ExecutorService writer = Executors.newSingleThreadExecutor(task ->
    {
        Thread thread = new Thread(task, "Hexalon-Links");
        thread.setDaemon(true);
        return thread;
    });

    /**
     * @param file        where links are kept
     * @param codeMinutes how long a code stays valid, read each time so a config reload takes effect
     */
    public LinkService(java.nio.file.Path file, Logger logger, EventBus events, IntSupplier codeMinutes)
    {
        this.logger = logger;
        this.store = new LinkStore(file, logger);
        this.events = events;
        this.codeMinutes = codeMinutes;
    }

    /** Reads the saved links. Call once, before anything else. */
    public void load() throws IOException
    {
        for (LinkedAccount account : store.load())
        {
            // The file is trusted, but never let two lines for one account or one user both survive.
            if (byMinecraft.containsKey(account.minecraftId()) || byDiscord.containsKey(account.discordId()))
            {
                logger.warn("Ignoring a duplicate link for {} / {}", account.minecraftId(), account.discordId().asString());
                continue;
            }
            put(account);
        }
        logger.info("Loaded {} linked account(s).", byMinecraft.size());
    }

    /**
     * Starts a link for a player. Any code they had before stops working.
     *
     * @return the code to enter in Discord
     */
    public synchronized String createCode(UUID minecraftId)
    {
        long now = System.currentTimeMillis();
        codes.values().removeIf(pending -> pending.expiresAt() <= now);
        codes.values().removeIf(pending -> pending.minecraftId().equals(minecraftId));

        String code;
        do
        {
            code = randomCode();
        }
        while (codes.containsKey(code));

        long lifetime = TimeUnit.MINUTES.toMillis(Math.max(1, codeMinutes.getAsInt()));
        codes.put(code, new Pending(minecraftId, now + lifetime));
        return code;
    }

    /** @return the minutes a freshly created code is valid for */
    public int codeMinutes()
    {
        return Math.max(1, codeMinutes.getAsInt());
    }

    /** Finishes a link from the Discord side. */
    public Completion complete(String rawCode, Snowflake discordId, String discordName)
    {
        LinkedAccount created;
        synchronized (this)
        {
            long now = System.currentTimeMillis();
            if (isLockedOut(discordId, now))
                return new Completion(Result.LOCKED_OUT, Optional.empty());

            if (byDiscord.containsKey(discordId))
                return new Completion(Result.DISCORD_ALREADY_LINKED, Optional.empty());

            final Pending pending = codes.get(normalize(rawCode));
            if (pending == null || pending.expiresAt() <= now || byMinecraft.containsKey(pending.minecraftId()))
            {
                recordFailure(discordId, now);
                return new Completion(Result.INVALID_CODE, Optional.empty());
            }

            codes.remove(normalize(rawCode));
            failures.remove(discordId);
            created = new LinkedAccount(pending.minecraftId(), discordId, discordName, Instant.ofEpochMilli(now));
            put(created);
        }

        save();
        events.call(new AccountLinkedEvent(created));
        return new Completion(Result.LINKED, Optional.of(created));
    }

    @Override
    public Optional<LinkedAccount> byMinecraft(UUID minecraftId)
    {
        return Optional.ofNullable(byMinecraft.get(minecraftId));
    }

    @Override
    public Optional<LinkedAccount> byDiscord(Snowflake discordId)
    {
        return Optional.ofNullable(byDiscord.get(discordId));
    }

    @Override
    public boolean unlink(UUID minecraftId)
    {
        return remove(byMinecraft.get(minecraftId));
    }

    @Override
    public boolean unlink(Snowflake discordId)
    {
        return remove(byDiscord.get(discordId));
    }

    @Override
    public Collection<LinkedAccount> all()
    {
        return List.copyOf(byMinecraft.values());
    }

    /** Writes pending changes and stops the writer thread. */
    public void close()
    {
        writer.shutdown();
        try
        {
            if (!writer.awaitTermination(5, TimeUnit.SECONDS))
                writer.shutdownNow();
        }
        catch (InterruptedException error)
        {
            writer.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private boolean remove(LinkedAccount account)
    {
        if (account == null)
            return false;

        synchronized (this)
        {
            // Another thread may have removed it between the lookup and here.
            if (!byMinecraft.remove(account.minecraftId(), account))
                return false;
            byDiscord.remove(account.discordId(), account);
        }

        save();
        events.call(new AccountUnlinkedEvent(account));
        return true;
    }

    private void put(LinkedAccount account)
    {
        byMinecraft.put(account.minecraftId(), account);
        byDiscord.put(account.discordId(), account);
    }

    /** Saves a snapshot on the writer thread; later snapshots simply replace earlier ones. */
    private void save()
    {
        final List<LinkedAccount> snapshot = new ArrayList<>(byMinecraft.values());
        try
        {
            writer.execute(() ->
            {
                try
                {
                    store.save(snapshot);
                }
                catch (IOException error)
                {
                    logger.error("Could not save the linked accounts", error);
                }
            });
        }
        catch (RuntimeException rejected) // closing
        {
            try
            {
                store.save(snapshot);
            }
            catch (IOException error)
            {
                logger.error("Could not save the linked accounts", error);
            }
        }
    }

    private boolean isLockedOut(Snowflake discordId, long now)
    {
        final Failures entry = failures.get(discordId);
        if (entry == null)
            return false;
        if (now - entry.windowStart > FAILURE_WINDOW_MILLIS)
        {
            failures.remove(discordId);
            return false;
        }
        return entry.count >= MAX_FAILURES;
    }

    private void recordFailure(Snowflake discordId, long now)
    {
        final Failures entry = failures.computeIfAbsent(discordId, id -> new Failures());
        if (entry.count == 0 || now - entry.windowStart > FAILURE_WINDOW_MILLIS)
        {
            entry.count = 0;
            entry.windowStart = now;
        }
        entry.count++;
    }

    private String randomCode()
    {
        final StringBuilder code = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++)
            code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        return code.toString();
    }

    /** Accepts lower case and a dash or spaces in the middle, e.g. {@code abc-234}. */
    private static String normalize(String code)
    {
        return code.toUpperCase(Locale.ROOT).replaceAll("[\\s-]", "");
    }
}
