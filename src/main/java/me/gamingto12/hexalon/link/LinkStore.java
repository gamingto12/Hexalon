package me.gamingto12.hexalon.link;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;

import discord4j.common.util.Snowflake;
import me.gamingto12.api.link.LinkedAccount;

/**
 * Keeps the links in a small text file, one account per line:
 * {@code <minecraft uuid> TAB <discord id> TAB <linked-at epoch millis> TAB <discord name>}.
 * Writes go to a temporary file first and are moved into place, so a crash cannot leave a half-written file.
 */
final class LinkStore
{
    private final Path file;
    private final Logger logger;

    LinkStore(Path file, Logger logger)
    {
        this.file = file;
        this.logger = logger;
    }

    /** Reads every valid line; a missing file is an empty store and bad lines are skipped with a warning. */
    List<LinkedAccount> load() throws IOException
    {
        final List<LinkedAccount> accounts = new ArrayList<>();
        if (!Files.exists(file))
            return accounts;

        int number = 0;
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8))
        {
            number++;
            if (line.isBlank() || line.startsWith("#"))
                continue;

            final String[] parts = line.split("\t", 4);
            try
            {
                if (parts.length < 3)
                    throw new IllegalArgumentException("expected at least 3 columns");
                accounts.add(new LinkedAccount(UUID.fromString(parts[0]), Snowflake.of(parts[1]),
                        parts.length > 3 ? parts[3] : "", Instant.ofEpochMilli(Long.parseLong(parts[2]))));
            }
            catch (RuntimeException error)
            {
                logger.warn("Ignoring line {} of {}: {}", number, file.getFileName(), error.getMessage());
            }
        }
        return accounts;
    }

    void save(Collection<LinkedAccount> accounts) throws IOException
    {
        final Path parent = file.toAbsolutePath().getParent();
        if (parent != null)
            Files.createDirectories(parent);

        final StringBuilder text = new StringBuilder("# Hexalon account links: minecraft uuid, discord id, linked at (epoch ms), discord name\n");
        for (LinkedAccount account : accounts)
        {
            text.append(account.minecraftId()).append('\t')
                    .append(account.discordId().asString()).append('\t')
                    .append(account.linkedAt().toEpochMilli()).append('\t')
                    .append(clean(account.discordName())).append('\n');
        }

        final Path temporary = Files.createTempFile(parent, "links-", ".tmp");
        try
        {
            Files.writeString(temporary, text, StandardCharsets.UTF_8);
            try
            {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            }
            catch (AtomicMoveNotSupportedException ignored)
            {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        }
        finally
        {
            Files.deleteIfExists(temporary);
        }
    }

    private static String clean(String name)
    {
        return name.replaceAll("[\\t\\r\\n]", " ");
    }
}
