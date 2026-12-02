package me.gamingto12.hexalon.config;

import java.util.List;
import java.util.Map;

import me.gamingto12.api.event.GameEventType;

/**
 * An immutable snapshot of {@code config.yml}. {@link HexalonConfig} swaps in a new snapshot on
 * reload, so code that reads {@code config.settings()} per use always sees current values without
 * ever observing a half-reloaded state.
 */
public record Settings(Discord discord, Chat chat, GameEvents gameEvents, Server server, Updater updater)
{
    /**
     * @param channels      configured channel IDs by name ({@code chat-id} becomes {@code chat})
     * @param adminRoleIds  role IDs allowed to use admin slash commands
     * @param minecraftFormat MiniMessage format for Discord messages shown in Minecraft
     * @param roleIgnoreList role names or IDs never shown in {@code minecraftFormat}
     */
    public record Discord(String token, String guildId, String activity, String invite,
                          Map<String, String> channels, List<String> adminRoleIds,
                          String minecraftFormat, List<String> roleIgnoreList, Console console)
    {
    }

    public record Console(boolean enabled, List<String> disallowedCommands)
    {
    }

    /**
     * @param channel        name of the channel in-game chat is sent to and read from
     * @param useDisplayName show players' display names instead of account names
     * @param format         plain-message format, used when webhooks are disabled or fail
     */
    public record Chat(String channel, boolean useDisplayName, boolean escapeMarkdown,
                       String format, Webhook webhook)
    {
    }

    /**
     * @param url            webhook URL for the chat channel; blank to create one automatically
     * @param name           name of the automatically created webhook
     * @param usernameFormat template with {@code {name}}, {@code {username}}, {@code {displayname}}
     * @param avatarUrl      template with {@code {uuid}} and {@code {name}}; blank for none
     */
    public record Webhook(boolean enabled, String url, String name, String usernameFormat, String avatarUrl)
    {
    }

    public record GameEvents(String channel, Map<GameEventType, GameEvent> events)
    {
        public GameEvent get(GameEventType type)
        {
            return events.getOrDefault(type, new GameEvent(false, ""));
        }
    }

    public record GameEvent(boolean enabled, String format)
    {
    }

    public record Server(String address, boolean ipResponder)
    {
    }

    public record Updater(boolean enabled, String jarUrl)
    {
    }
}