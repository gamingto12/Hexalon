package me.gamingto12.hexalon;

import java.io.File;
import java.time.Instant;

import me.gamingto12.api.HexalonApi;
import me.gamingto12.api.minecraft.command.CommandLoader;
import me.gamingto12.api.minecraft.command.HexalonCommand;
import me.gamingto12.api.minecraft.listener.ListenerLoader;
import me.gamingto12.hexalon.discord.command.builtin.*;
import me.gamingto12.hexalon.link.LinkNotifier;
import me.gamingto12.hexalon.link.LinkService;
import me.gamingto12.hexalon.minecraft.HexalonCMD;
import me.gamingto12.hexalon.minecraft.LinkCMD;
import me.gamingto12.hexalon.minecraft.UnlinkCMD;
import org.bstats.bukkit.Metrics;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.plugin.java.JavaPlugin;
import me.gamingto12.api.HexalonApiProvider;
import me.gamingto12.hexalon.bridge.DiscordChatRelay;
import me.gamingto12.hexalon.bridge.GameChatRelay;
import me.gamingto12.hexalon.bridge.GameEventRelay;
import me.gamingto12.hexalon.minecraft.MinecraftListener;
import me.gamingto12.hexalon.config.HexalonConfig;
import me.gamingto12.hexalon.config.Settings;
import me.gamingto12.hexalon.console.ConsoleBridge;
import me.gamingto12.hexalon.discord.DiscordService;
import me.gamingto12.hexalon.discord.command.ConsoleCommandService;
import me.gamingto12.hexalon.discord.command.SlashCommandManager;
import me.gamingto12.hexalon.discord.webhook.DiscordWebhookService;
import me.gamingto12.hexalon.event.SimpleEventBus;
import me.gamingto12.api.BuildInfo;
import me.gamingto12.hexalon.update.UpdateChecker;
import me.gamingto12.hexalon.util.ServerThread;
import reactor.core.scheduler.Scheduler;

/**
 * Plugin entry point. It only wires services together; each built-in feature registers itself
 * through the {@link me.gamingto12.api.HexalonApi}
 */
public final class Hexalon extends JavaPlugin implements Listener
{
    private HexalonConfig config;
    private SimpleEventBus events;
    private DiscordService discord;
    private DiscordWebhookService webhooks;
    private SlashCommandManager commands;
    private ConsoleBridge console;
    private GameEventRelay gameEvents;
    private LinkService links;

    /** @return the current configuration snapshot. */
    public Settings settings()
    {
        return config.settings();
    }

    @Override
    public void onEnable()
    {
        try
        {
            saveDefaultConfig();
            getConfig().options().copyDefaults(true);
            saveConfig();

            final File pluginFile = getFile();
            final BuildInfo build = BuildInfo.load(this, pluginFile);
            final Scheduler serverThread = ServerThread.scheduler(this);

            config = new HexalonConfig(this);
            events = new SimpleEventBus(getSLF4JLogger());
            discord = new DiscordService(this, config, events);
            webhooks = new DiscordWebhookService(config, discord.channels());
            commands = new SlashCommandManager(this, config, discord, serverThread);
            links = new LinkService(getDataFolder().toPath().resolve("links.txt"), getSLF4JLogger(), events,
                    () -> getConfig().getInt("link.code-minutes", 10));
            links.load();

            final HexalonApi api = new HexalonApiImpl(build.version(), discord, events, commands, webhooks, links);
            HexalonApiProvider.register(api);

            // Built-in features use the public API exactly like third-party plugins do.
            console = new ConsoleBridge(api);
            gameEvents = new GameEventRelay(getSLF4JLogger(), config, api);
            final ConsoleCommandService consoleCommands = new ConsoleCommandService(config, serverThread);
            final DiscordChatRelay discordChat = new DiscordChatRelay(this, config, api, consoleCommands);
            api.events().subscribe(this, commands);
            api.events().subscribe(this, console);
            api.events().subscribe(this, gameEvents);
            api.events().subscribe(this, discordChat);

            api.commands().register(this, new ConsoleCommand(getSLF4JLogger(), consoleCommands));
            api.commands().register(this, new ListCommand());
            api.commands().register(this, new TpsCommand());
            api.commands().register(this, new UptimeCommand(Instant.now()));
            final boolean linking = getConfig().getBoolean("link.enabled", true);
            if (linking)
            {
                api.events().subscribe(this, new LinkNotifier(this));
                api.commands().register(this, new LinkSlashCommand(links));
                api.commands().register(this, new UnlinkSlashCommand(links));
            }

            final GameChatRelay chat = new GameChatRelay(getSLF4JLogger(), config, api);
            new ListenerLoader(this).add(new MinecraftListener(this, chat, gameEvents)).loadListeners();
            getServer().getPluginManager().registerEvents(this, this);

            final CommandLoader minecraftCommands = new CommandLoader(this).add(new HexalonCMD(this, api, build));
            if (linking)
                minecraftCommands.add(new LinkCMD(this, links), new UnlinkCMD(this, links));
            minecraftCommands.registerOn();

            discord.start();

            new Metrics(this, 34451);
            new UpdateChecker(this, config, build, pluginFile.toPath()).start();
            getSLF4JLogger().info("Hexalon enabled successfully.");
        }
        catch (Exception error)
        {
            getSLF4JLogger().error("Failed to enable Hexalon", error);
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    @Override
    public void onDisable()
    {
        getSLF4JLogger().info("Disabling Hexalon");
        if (gameEvents != null)
            gameEvents.serverStopping();
        HexalonApiProvider.unregister();
        if (discord != null)
            discord.stop(); // also stops the console bridge via DiscordShutdownEvent
        if (webhooks != null)
            webhooks.close();
        if (links != null)
            links.close();
        new ListenerLoader(this).unloadListeners();
    }

    /** Re-reads {@code config.yml}. Reconnects to Discord only if the bot token changed. */
    public void reloadAll()
    {
        String oldToken = config.settings().discord().token();
        config.reload();
        webhooks.invalidateCache();

        if (!oldToken.equals(config.settings().discord().token()))
        {
            discord.stop();
            discord.start();
        }
        else
        {
            discord.refreshPresence();
            commands.sync();
            console.restart();
        }
    }

    /** Removes everything another plugin registered through the API when that plugin is disabled. */
    @EventHandler
    public void onPluginDisable(PluginDisableEvent event)
    {
        if (event.getPlugin() == this)
            return;
        events.unsubscribeAll(event.getPlugin());
        commands.unregisterAll(event.getPlugin());
    }
}
