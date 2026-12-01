# Hexalon

Hexalon is a Paper plugin that bridges in-game chat and server events with Discord. It is built on
[Discord4J](https://discord4j.com/) and exposes an API so other plugins can use the same Discord
connection.

## Features

- Two-way chat bridge between a Minecraft server and a Discord channel
- **Webhook chat**: in-game messages appear in Discord under the player's name with their skin head as
  the avatar (optional, see below)
- Join, quit, death and server start/stop announcements, each with its own format
- Slash commands: `/list`, `/tps`, `/uptime` and an admin-only `/console`
- Optional console mirroring and command running from a Discord channel
- A public API for other plugins (events, slash commands, channels, webhooks)

## Setup

1. Create a bot at <https://discord.com/developers/applications> and enable the **Message Content**
   intent.
2. Invite it to your server. For webhook chat it also needs **Manage Webhooks** in the chat channel.
3. Put the token, guild ID and channel IDs into `plugins/Hexalon/config.yml` and run `/hexalon reload`.

Every option is documented in [`config.yml`](src/main/resources/config.yml).

### Webhook chat

```yaml
chat:
  use-display-name: false        # true shows "[Admin] Steve" instead of "Steve"
  webhook:
    enabled: true
    username-format: "{name}"    # {name}, {username}, {displayname}
    avatar-url: "https://mc-heads.net/avatar/{uuid}/128"
```

If the webhook cannot be used (missing permission, deleted webhook, Discord outage) the message is sent
as a normal bot message using `chat.format`, so chat is never lost. Mentions are always suppressed, so
players cannot ping `@everyone` through the bridge.

## Developer API

Package `me.gamingto12.api` is the public API. Everything under `me.gamingto12.hexalon` is internal and
may change. Hexalon's own features are built on the API, so it is exercised the same way you will use it.

Add Hexalon as a `compileOnly` dependency (the built `Hexalon.jar` works as a file dependency), and
declare it in your `paper-plugin.yml`:

```yaml
dependencies:
  server:
    Hexalon:
      load: BEFORE
      required: true # Set to false if it is an optional integration
```

If using a normal `plugin.yml` file, you can either add it as a `softdepend` or a `depend`. It should look something like this:

```yaml
depend: Hexalon
# OR
softdepend: Hexalon
```

Here is an example on how to use the Hexalon API in your plugin.
```java
HexalonApi api = HexalonApi.get();

// Events (DiscordSRV-style @Subscribe)
api.events().subscribe(this, new Object() {
    @Subscribe(priority = ListenerPriority.HIGH, ignoreCancelled = true)
    public void onChat(GameChatMessagePreProcessEvent event) {
        if (event.getMessage().startsWith("!")) event.setCancelled(true); // keep commands out of Discord
    }

    @Subscribe
    public void onReady(DiscordReadyEvent event) {
        GatewayDiscordClient client = event.getClient(); // attach your own Discord4J handlers
    }
});

// Slash commands
api.commands().register(this, new SlashCommand() {
    public String name() { return "hello"; }
    public String description() { return "Say hello"; }
    public Mono<Void> execute(ChatInputInteractionEvent event) { return event.reply("Hello!"); }
});

// Named channels and webhooks
api.channels().send("chat", "Hello from my plugin!").subscribe();
api.webhooks().sendAsPlayer("chat", player, "Hi from the lobby");
api.webhooks().send("chat", new WebhookMessage("Announcer", null, "Restart in 5 minutes"));
```

| Event | Fired | Cancellable |
| --- | --- | --- |
| `DiscordReadyEvent` / `DiscordShutdownEvent` | Bot logged in / about to log out | no |
| `GameChatMessagePreProcessEvent` | In-game chat, before it goes to Discord | yes |
| `GameEventMessagePreProcessEvent` | Join, quit, death, server start/stop, before sending | yes |
| `DiscordMessagePreProcessEvent` | Discord chat message, before it is shown in Minecraft | yes |

Events run synchronously on the firing thread (the async chat thread or a Discord4J thread), so schedule
onto the server thread before touching the Bukkit API. Listeners and commands registered by a plugin are
removed automatically when that plugin is disabled.

## Compiling

You need JDK 25. Use `gradlew.bat clean build` on Windows or `./gradlew clean build` on macOS/Linux. The
plugin JAR is `build/libs/Hexalon.jar`.

## Contributing

Contributions are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md) for contribution guidelines.

## Issues

Report bugs and request features in the [GitHub issue tracker](https://github.com/gamingto12/Hexalon/issues).
Include relevant server and plugin logs when reporting a bug.