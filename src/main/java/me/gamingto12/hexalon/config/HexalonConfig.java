package me.gamingto12.hexalon.config;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import me.gamingto12.api.event.GameEventType;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/** Loads {@code config.yml} into immutable {@link Settings} snapshots. */
public final class HexalonConfig
{
    public static final String DEFAULT_AVATAR_URL = "https://mc-heads.net/avatar/{uuid}/128";
    public static final String DEFAULT_CHAT_CHANNEL = "chat";

    private final JavaPlugin plugin;
    private volatile Settings settings;

    public HexalonConfig(JavaPlugin plugin)
    {
        this.plugin = plugin;
        this.settings = parse(plugin.getConfig());
    }

    /** @return the current settings. Do not cache the result across reloads. */
    public Settings settings()
    {
        return settings;
    }

    /** Re-reads {@code config.yml} from disk. */
    public void reload()
    {
        plugin.reloadConfig();
        settings = parse(plugin.getConfig());
    }

    private static Settings parse(FileConfiguration c)
    {
        Settings.Discord discord = new Settings.Discord(
                str(c, "discord.token", ""),
                str(c, "discord.guild-id", ""),
                str(c, "discord.activity", ""),
                str(c, "discord.invite", ""),
                parseChannels(c.getConfigurationSection("discord.channels")),
                strings(c, "discord.adminRoleIds"),
                c.getString("discord.format", ""),
                strings(c, "discord.chat-role-ignore-list"),
                new Settings.Console(
                        c.getBoolean("discord.console.enabled", false),
                        strings(c, "discord.console.disallowed-commands")));

        Settings.Chat chat = new Settings.Chat(
                str(c, "chat.channel", DEFAULT_CHAT_CHANNEL).toLowerCase(Locale.ROOT),
                c.getBoolean("chat.use-display-name", false),
                c.getBoolean("chat.escape-markdown", true),
                c.getString("chat.format", "**{player}** » {message}"),
                new Settings.Webhook(
                        c.getBoolean("chat.webhook.enabled", false),
                        str(c, "chat.webhook.url", ""),
                        str(c, "chat.webhook.name", "Hexalon"),
                        c.getString("chat.webhook.username-format", "{name}"),
                        str(c, "chat.webhook.avatar-url", DEFAULT_AVATAR_URL)));

        Map<GameEventType, Settings.GameEvent> events = new EnumMap<>(GameEventType.class);
        for (GameEventType type : GameEventType.values())
        {
            String path = "game-events." + type.name().toLowerCase(Locale.ROOT).replace('_', '-');
            events.put(type, new Settings.GameEvent(
                    c.getBoolean(path + ".enabled", true),
                    c.getString(path + ".format", "")));
        }
        Settings.GameEvents gameEvents = new Settings.GameEvents(
                str(c, "game-events.channel", DEFAULT_CHAT_CHANNEL).toLowerCase(Locale.ROOT), Map.copyOf(events));

        return new Settings(
                discord,
                chat,
                gameEvents,
                new Settings.Server(str(c, "server.address", ""), c.getBoolean("server.ip-responder", true)),
                new Settings.Updater(c.getBoolean("updater.enabled", true), str(c, "updater.jar-url", "")));
    }

    /** {@code chat-id: 123} becomes channel {@code chat}; keys without the {@code -id} suffix are kept. */
    private static Map<String, String> parseChannels(ConfigurationSection section)
    {
        Map<String, String> channels = new LinkedHashMap<>();
        if (section == null)
            return Map.of();

        for (String key : section.getKeys(false))
        {
            String id = toText(section.get(key));
            if (id.isEmpty())
                continue;
            String name = key.endsWith("-id") ? key.substring(0, key.length() - 3) : key;
            channels.put(name.toLowerCase(Locale.ROOT), id);
        }
        return Map.copyOf(channels);
    }

    private static String str(FileConfiguration c, String path, String fallback)
    {
        Object value = c.get(path);
        return value == null ? fallback : toText(value);
    }

    private static List<String> strings(FileConfiguration c, String path)
    {
        return c.getStringList(path).stream()
                .map(String::trim)
                .filter(entry -> !entry.isEmpty())
                .toList();
    }

    // IDs may be written as bare YAML numbers, so everything is normalised through toString.
    private static String toText(Object value)
    {
        return value == null ? "" : value.toString().trim();
    }
}
