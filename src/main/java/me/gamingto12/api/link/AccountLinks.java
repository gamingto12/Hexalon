package me.gamingto12.api.link;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

import discord4j.common.util.Snowflake;

/**
 * Which Discord account belongs to which Minecraft account. Players link themselves: {@code /link} in game gives a
 * short code, and {@code /link <code>} in Discord completes it, so a link always means the same person controls both.
 *
 * <pre>{@code
 * Optional<UUID> player = HexalonApi.get().links().uuid(event.getInteraction().getUser().getId());
 * }</pre>
 *
 * Lookups are in memory and safe to call from any thread. Use {@link me.gamingto12.api.event.AccountLinkedEvent} and
 * {@link me.gamingto12.api.event.AccountUnlinkedEvent} to react to changes.
 */
public interface AccountLinks
{
    Optional<LinkedAccount> byMinecraft(UUID minecraftId);

    Optional<LinkedAccount> byDiscord(Snowflake discordId);

    /** @return the Minecraft account linked to a Discord user, if any */
    default Optional<UUID> uuid(Snowflake discordId)
    {
        return byDiscord(discordId).map(LinkedAccount::minecraftId);
    }

    /** @return the Discord user linked to a Minecraft account, if any */
    default Optional<Snowflake> discordId(UUID minecraftId)
    {
        return byMinecraft(minecraftId).map(LinkedAccount::discordId);
    }

    default boolean isLinked(UUID minecraftId)
    {
        return byMinecraft(minecraftId).isPresent();
    }

    /** Removes a link. @return whether there was one */
    boolean unlink(UUID minecraftId);

    /** Removes a link. @return whether there was one */
    boolean unlink(Snowflake discordId);

    /** A snapshot of every link. */
    Collection<LinkedAccount> all();
}
