package me.gamingto12.hexalon.discord.command;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

import discord4j.common.util.Snowflake;
import discord4j.core.GatewayDiscordClient;
import discord4j.core.event.domain.interaction.ChatInputInteractionEvent;
import discord4j.core.object.entity.Member;
import discord4j.discordjson.json.ApplicationCommandRequest;
import discord4j.discordjson.json.ImmutableApplicationCommandRequest;
import discord4j.rest.RestClient;
import me.gamingto12.api.command.CommandRegistry;
import me.gamingto12.api.command.SlashCommand;
import me.gamingto12.api.event.DiscordReadyEvent;
import me.gamingto12.api.event.Subscribe;
import me.gamingto12.hexalon.config.HexalonConfig;
import me.gamingto12.hexalon.discord.DiscordService;
import me.gamingto12.hexalon.discord.Embeds;
import org.bukkit.plugin.Plugin;
import org.slf4j.Logger;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;

/** {@link CommandRegistry} that registers commands with Discord and dispatches interactions. */
public final class SlashCommandManager implements CommandRegistry
{
    private record Entry(Plugin owner, SlashCommand command) {}

    private static final Pattern VALID_NAME = Pattern.compile("^[-_\\p{L}\\p{N}]{1,32}$");
    private static final long SYNC_DELAY_TICKS = 20L;

    private final Plugin plugin;
    private final Logger logger;
    private final HexalonConfig config;
    private final DiscordService discord;
    private final Scheduler serverThread;
    private final Map<String, Entry> commands = new ConcurrentHashMap<>();
    private final AtomicBoolean syncQueued = new AtomicBoolean();

    public SlashCommandManager(Plugin plugin, HexalonConfig config, DiscordService discord, Scheduler serverThread)
    {
        this.plugin = plugin;
        this.logger = plugin.getSLF4JLogger();
        this.config = config;
        this.discord = discord;
        this.serverThread = serverThread;
    }

    @Override
    public void register(Plugin owner, SlashCommand command)
    {
        String name = command.name().toLowerCase(Locale.ROOT);
        if (!VALID_NAME.matcher(name).matches())
            throw new IllegalArgumentException("Invalid slash command name '" + command.name()
                    + "': use 1-32 letters, digits, '-' or '_'");
        if (commands.putIfAbsent(name, new Entry(owner, command)) != null)
            throw new IllegalArgumentException("A slash command named '" + name + "' is already registered");
        sync();
    }

    @Override
    public void unregister(SlashCommand command)
    {
        if (commands.values().removeIf(entry -> entry.command() == command))
            sync();
    }

    @Override
    public void unregisterAll(Plugin owner)
    {
        if (commands.values().removeIf(entry -> entry.owner() == owner))
            sync();
    }

    @Override
    public Collection<SlashCommand> commands()
    {
        return commands.values().stream().map(Entry::command).toList();
    }

    @Override
    public void sync()
    {
        if (!discord.isConnected() || !plugin.isEnabled() || !syncQueued.compareAndSet(false, true))
            return;
        // Debounced: several registrations in a row result in a single request to Discord.
        plugin.getServer().getScheduler().runTaskLaterAsynchronously(plugin, this::pushToDiscord, SYNC_DELAY_TICKS);
    }

    @Subscribe
    public void onReady(DiscordReadyEvent event)
    {
        event.getClient().on(ChatInputInteractionEvent.class, this::handle).subscribe();
        sync();
    }

    private void pushToDiscord()
    {
        syncQueued.set(false);
        GatewayDiscordClient gateway = discord.client().orElse(null);
        if (gateway == null)
            return;

        final List<ApplicationCommandRequest> requests = new ArrayList<>();
        for (Entry entry : commands.values())
        {
            ImmutableApplicationCommandRequest build = ApplicationCommandRequest.builder()
                    .name(entry.command().name().toLowerCase(Locale.ROOT))
                    .description(entry.command().description())
                    .addAllOptions(entry.command().options())
                    .build();
            requests.add(build);
        }

        String guildId = config.settings().discord().guildId();
        long guild = 0;
        if (!guildId.isBlank())
        {
            try {
                guild = Long.parseLong(guildId);
            } catch (NumberFormatException error) {
                logger.error("discord.guild-id '{}' is not a valid ID; slash commands were not registered.", guildId);
                return;
            }
        }

        RestClient rest = gateway.getRestClient();
        long guildTarget = guild;
        rest.getApplicationId()
                .flatMapMany(applicationId -> guildTarget == 0
                        ? rest.getApplicationService().bulkOverwriteGlobalApplicationCommand(applicationId, requests)
                        : rest.getApplicationService().bulkOverwriteGuildApplicationCommand(
                                applicationId, guildTarget, requests))
                .count()
                .subscribe(
                        count -> logger.info("Registered {} slash command(s) {}.", count,
                                guildTarget == 0 ? "globally" : "in guild " + guildTarget),
                        error -> logger.error("Could not register slash commands.", error));
    }

    private Mono<Void> handle(ChatInputInteractionEvent event)
    {
        Entry entry = commands.get(event.getCommandName().toLowerCase(Locale.ROOT));
        if (entry == null)
            return Mono.empty();

        SlashCommand command = entry.command();
        if (command.adminOnly() && !hasAdminAccess(event))
        {
            return event.reply()
                    .withEmbeds(Embeds.error("Permission denied", "You do not have permission to use this command."))
                    .withEphemeral(true);
        }

        Mono<Void> run = Mono.defer(() -> command.execute(event));
        if (command.runsOnServerThread())
            run = run.subscribeOn(serverThread);

        return run.onErrorResume(error ->
        {
            logger.error("Error while executing slash command '{}'", command.name(), error);
            var failure = Embeds.error("Command failed", "An unexpected error occurred while running that command.");
            // If the command already replied or deferred, reply() fails and a follow-up is sent instead.
            return event.reply().withEmbeds(failure).withEphemeral(true)
                    .onErrorResume(ignored -> event.createFollowup().withEmbeds(failure).withEphemeral(true).then())
                    .onErrorResume(ignored -> Mono.empty());
        });
    }

    private boolean hasAdminAccess(ChatInputInteractionEvent event)
    {
        List<String> adminRoleIds = config.settings().discord().adminRoleIds();
        if (adminRoleIds.isEmpty())
            return false;
        return event.getInteraction().getMember()
                .map(Member::getRoleIds)
                .map(roles -> roles.stream().map(Snowflake::asString).anyMatch(adminRoleIds::contains))
                .orElse(false);
    }
}
