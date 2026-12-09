package me.gamingto12.api.link;

import java.time.Instant;
import java.util.UUID;

import discord4j.common.util.Snowflake;

/**
 * A Minecraft account that a player has proven to own from a Discord account.
 *
 * @param minecraftId the player's UUID
 * @param discordId   the Discord user's ID
 * @param discordName the Discord username at the time of linking (display only; it may have changed since)
 * @param linkedAt    when the accounts were linked
 */
public record LinkedAccount(UUID minecraftId, Snowflake discordId, String discordName, Instant linkedAt)
{
}
