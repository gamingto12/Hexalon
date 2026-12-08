# Hexalon

Hexalon is a Paper plugin that bridges your Minecraft server and Discord. It is built on
[Discord4J](https://discord4j.com/) and exposes an API, so other plugins can share its Discord
connection instead of each running their own bot.

- [Features](#features)
- [Installation](#installation)
- [Configuration](#configuration)
- [Commands and permissions](#commands-and-permissions)
- [Developer API](#developer-api)
- [Releases and updates](#releases-and-updates)
- [Compiling](#compiling) · [Contributing](#contributing) · [Issues](#issues)

## Features

- Two-way chat bridge between a Minecraft server and a Discord channel
- **Webhook chat**: in-game messages appear in Discord under the player's name with their skin head as the
  avatar (optional)
- Join, first-join, quit, death and server start/stop announcements, each with its own format
- Slash commands: `/list`, `/tps`, `/uptime` and an admin-only `/console`
- Optional console mirroring, and running commands from a Discord channel
- A public API for other plugins: events, slash commands, named channels and webhooks

## Installation

**Requirements:** a Paper server (26.2 or newer) running Java 25.

### 1. Create the Discord bot

1. Open the [Discord Developer Portal](https://discord.com/developers/applications) and create an application.
2. Under **Bot**, copy the token and enable the **Message Content Intent**.
3. Under **OAuth2 → URL Generator**, pick the scopes `bot` and `applications.commands`, then invite the bot to
   your server. It needs *View Channel*, *Send Messages* and *Embed Links* in your channels. For webhook chat
   it also needs **Manage Webhooks** in the chat channel.

### 2. Install the plugin

1. Download `Hexalon.jar` from the [latest release](https://github.com/gamingto12/Hexalon/releases/latest) and
   put it in your server's `plugins/` folder.
2. Start the server once so `plugins/Hexalon/config.yml` is created, then stop it.
3. Enable Discord's *Developer Mode* (User Settings → Advanced), then right-click your server and channels →
   **Copy ID**. Fill in `discord.token`, `discord.guild-id` and `discord.channels.chat-id`.
4. Start the server, or run `/hexalon reload` if it is already running. `/hexalon status` shows whether the bot
   is connected.

## Configuration

Every option is documented in [`config.yml`](src/main/resources/config.yml). Run `/hexalon reload` after editing;
only a changed bot token causes a reconnect. The options most people change:

| Option | What it does |
| --- | --- |
| `discord.channels.<name>-id` | Named channels. `chat-id` is the chat bridge, `console-id` is the optional console channel. Any extra `<name>-id` you add can be used by other plugins through the API. |
| `discord.adminRoleIds` | Discord roles allowed to use admin slash commands such as `/console`. |
| `discord.format` | How Discord messages look in Minecraft (MiniMessage). |
| `chat.use-display-name` | `true` shows full display names (prefixes, nicknames), `false` shows the account name. |
| `chat.escape-markdown` | Stops players from formatting their Discord messages with `*`, `_`, etc. |
| `game-events.*` | Turn each announcement on or off and change its text. |
| `discord.console.*` | Allow running commands from Discord, and list commands that are refused. |

Text shown in Minecraft uses [MiniMessage](https://docs.advntr.dev/minimessage/format.html); text sent to
Discord uses Discord Markdown. Placeholders such as `{player}`, `{username}`, `{displayname}` and `{message}`
are listed next to each option in the config.

### Webhook chat

By default chat is sent by the bot (`**Steve** » hello`). With webhook chat, each message appears as its own
author, with the player's name and skin head:

```yaml
chat:
  use-display-name: false        # true shows "[Admin] Steve" instead of "Steve"
  webhook:
    enabled: true
    url: ""                      # leave blank to let Hexalon find or create a webhook automatically
    username-format: "{name}"    # {name}, {username}, {displayname}
    avatar-url: "https://mc-heads.net/avatar/{uuid}/128"   # {uuid}, {name}
```

- With `url` blank, the bot needs **Manage Webhooks** in the chat channel and creates a webhook called
  `chat.webhook.name`. If you would rather not grant that permission, create a webhook yourself
  (Channel settings → Integrations → Webhooks) and paste its URL into `url`.
- If the webhook cannot be used (missing permission, deleted webhook, Discord outage), the message is sent as
  a normal bot message using `chat.format`, so chat is never lost.
- Mentions are always suppressed, so players cannot ping `@everyone` through the bridge.
- Webhook names that Discord rejects (such as ones containing "discord" or "clyde") are adjusted automatically.

## Commands and permissions

| Minecraft command | Who | What it does |
| --- | --- | --- |
| `/hexalon help` | everyone | Lists commands |
| `/hexalon invite` | everyone | Shows your Discord invite (`discord.invite`) |
| `/hexalon status` | `hexalon.admin` | Shows the Discord connection state |
| `/hexalon reload` | `hexalon.admin` | Reloads `config.yml` |
| `/hexalon broadcast <message>` | `hexalon.admin` | Sends a message to the Discord chat channel |

`hexalon.admin` defaults to operators. Discord slash commands (`/list`, `/tps`, `/uptime`, `/console`) appear
in the server where the bot was invited; `/console` is limited to the roles in `discord.adminRoleIds`.

## Developer API

Package `me.gamingto12.api` is the public API and stays stable between releases. Everything under
`me.gamingto12.hexalon` is internal and may change without notice. Hexalon's own features are built on the API,
so it is exercised exactly the way you will use it.

### Adding Hexalon as a dependency

The API is published as `me.gamingto12:hexalon-api` to a Maven repository at `https://gamingto12.me/maven`.
Use `compileOnly` / `provided`: Hexalon is already on the server, so you must not shade it into your own jar.
The artifact brings Discord4J along as a transitive dependency, so you only declare Hexalon and the Paper API.
Replace `1.3.0` with the [latest release](https://github.com/gamingto12/Hexalon/releases/latest). Only tagged
releases are published.

#### Gradle (Kotlin DSL)

```kotlin
repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://gamingto12.me/maven")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.2.build.+")
    compileOnly("me.gamingto12:hexalon-api:1.3.0")
}
```

#### Gradle (Groovy DSL)

```groovy
repositories {
    mavenCentral()
    maven { url = 'https://repo.papermc.io/repository/maven-public/' }
    maven { url = 'https://gamingto12.me/maven' }
}

dependencies {
    compileOnly 'io.papermc.paper:paper-api:26.2.build.+'
    compileOnly 'me.gamingto12:hexalon-api:1.3.0'
}
```

#### Maven

```xml
<repositories>
    <repository>
        <id>papermc</id>
        <url>https://repo.papermc.io/repository/maven-public/</url>
    </repository>
    <repository>
        <id>gamingto12</id>
        <url>https://gamingto12.me/maven</url>
    </repository>
</repositories>

<dependencies>
    <dependency>
        <groupId>io.papermc.paper</groupId>
        <artifactId>paper-api</artifactId>
        <version>26.2.build.(number)</version>
        <scope>provided</scope>
    </dependency>
    <dependency>
        <groupId>me.gamingto12</groupId>
        <artifactId>hexalon-api</artifactId>
        <version>1.3.0</version>
        <scope>provided</scope>
    </dependency>
</dependencies>
```

Source jars are published alongside, so your IDE can show the API's documentation.

### Declaring the dependency in your plugin

So that Hexalon loads before your plugin, declare it.

**`paper-plugin.yml`:**

```yaml
dependencies:
  server:
    Hexalon:
      load: BEFORE
      required: true      # use false for an optional integration
      join-classpath: true   # the default; needed so your plugin can see Hexalon's classes
```

**`plugin.yml`:**

```yaml
depend: [Hexalon]        # Hexalon is required
# or
softdepend: [Hexalon]    # Hexalon is optional
```

### Optional integration

If Hexalon is optional for your plugin, keep every reference to `me.gamingto12.api` (and to Discord4J) inside
one class that you only touch after checking the plugin is present. Otherwise the JVM throws
`NoClassDefFoundError` on servers without Hexalon.

```java
if (getServer().getPluginManager().isPluginEnabled("Hexalon")) {
    new MyDiscordIntegration(this).enable();   // the only class that imports me.gamingto12.api
}
```

### Using the API

```java
HexalonApi api = HexalonApi.get();   // throws IllegalStateException if Hexalon is not enabled
HexalonApi.isAvailable();            // safe check
```

| Method | What it gives you |
| --- | --- |
| `api.events()` | Subscribe to Hexalon events |
| `api.commands()` | Register Discord slash commands |
| `api.channels()` | Send to named channels (`chat`, `console`, and any extra `<name>-id` in the config) |
| `api.webhooks()` | Post under a custom name and avatar |
| `api.client()` | The Discord4J `GatewayDiscordClient`, empty while the bot is offline |
| `api.isConnected()`, `api.version()` | Connection state and Hexalon's version |

#### Events

```java
HexalonApi api = HexalonApi.get();

api.events().subscribe(this, new Object() {
    @Subscribe(priority = ListenerPriority.HIGH, ignoreCancelled = true)
    public void onChat(GameChatMessagePreProcessEvent event) {
        if (event.getMessage().startsWith("!")) event.setCancelled(true); // keep "commands" out of Discord
    }

    @Subscribe
    public void onReady(DiscordReadyEvent event) {
        GatewayDiscordClient client = event.getClient(); // attach your own Discord4J handlers
    }
});
```

| Event | Fired | Cancellable |
| --- | --- | --- |
| `DiscordReadyEvent` / `DiscordShutdownEvent` | Bot logged in / about to log out | no |
| `GameChatMessagePreProcessEvent` | In-game chat, before it goes to Discord | yes |
| `GameEventMessagePreProcessEvent` | Join, first join, quit, death, server start/stop, before sending | yes |
| `DiscordMessagePreProcessEvent` | Discord chat message, before it is shown in Minecraft | yes |

Pre-process events let you change the message (`setMessage`) or channel (`setChannel`) as well as cancel them.
Events run **synchronously on the thread that fires them** (Paper's async chat thread or a Discord4J thread),
so schedule onto the server thread before touching the Bukkit API. A `@Subscribe` method must be `public`
and take exactly one event parameter. Listeners are removed automatically when your plugin is disabled.

`DiscordReadyEvent` fires on every new connection (including a reload that changes the token). If Hexalon is
already connected when your plugin enables, you will not receive it, so check `api.client()` as well:

```java
api.client().ifPresent(this::attach);   // already connected
// ... and handle DiscordReadyEvent for later connections
```

#### Slash commands

```java
api.commands().register(this, new SlashCommand() {
    public String name() { return "hello"; }
    public String description() { return "Say hello"; }
    public Mono<Void> execute(ChatInputInteractionEvent event) { return event.reply("Hello!"); }
});
```

Commands are pushed to Discord shortly after registration and removed when your plugin is disabled. Override
`options()` for arguments and `adminOnly()` to restrict a command to the configured admin roles. By default
`execute` runs on the Minecraft server thread so the Bukkit API is safe to use; override
`runsOnServerThread()` to return `false` for commands that only talk to Discord. Command names are unique, so
register under a distinctive name (an `IllegalArgumentException` is thrown if it is taken).

#### Channels and webhooks

```java
// Plain bot messages (mentions are suppressed, long text is truncated to 2000 characters)
api.channels().send("chat", "Hello from my plugin!").subscribe();

// Webhooks: a custom name and avatar
api.webhooks().sendAsPlayer("chat", player, "Hi from the lobby");
api.webhooks().send("chat", new WebhookMessage("Announcer", null, "Restart in 5 minutes"));
```

The Discord4J methods return `Mono`s, which do nothing until subscribed. Webhook methods return
`CompletableFuture`s that fail if delivery fails; check `api.webhooks().isEnabled()` and fall back to
`channels().send(...)` if you need guaranteed delivery.

## Releases and updates

The in-game update checker announces **releases only**. The website (`gamingto12.me`) and GitHub Releases carry
tagged releases and nothing else; ordinary commits are built by `build.yml` for testing but never published.

Updates are signed. Every release jar is signed in CI with an Ed25519 key, and the plugin installs a downloaded
update only if `Hexalon.jar.sig` verifies against the public key bundled in the plugin and the jar's own
`paper-plugin.yml` version equals the advertised version. A compromised website therefore cannot push code to
servers. Until a key is configured, updates are announced but never downloaded. Downloaded updates go to
`plugins/update/` and take effect on the next restart. Set `updater.enabled: false` to turn this off.

### Maintainers: one-time key setup

1. `java tools/UpdateKeys.java keygen` prints a public and a private key.
2. Put the **public** key in `src/main/resources/update-public-key.txt` and commit it. It is meant to be public.
3. Add the **private** key as the repository secret `UPDATE_SIGNING_KEY` and **never commit it**. Also keep
   `WEBSITE_PUBLISH_TOKEN` (push access to the website repository).

### Maintainers: making a release

```
git tag v1.3.0
git push origin v1.3.0
```

`release.yml` checks that the tag is `vX.Y.Z` and on `main`, runs the tests, builds and signs the jar, creates the
GitHub Release, and publishes the jar, signature, `hexalon` version file and the `hexalon-api` Maven artifact
(`gamingto12.me/maven`) to the website, but only if the version is newer than what the site already has.

### Minecraft helpers: commands and listeners

The API is not limited to Discord. `me.gamingto12.api.minecraft` has base classes for Paper commands and
listeners that work in any plugin, with or without a Discord connection. Hexalon's own `/hexalon` command and
event listener are built on them.

#### Commands

Write a command by extending `HexalonCommand` and annotating it with `@CommandParameters`. `build` describes the
Brigadier argument tree; `executes(...)` adds the permission re-check and error handling.

```java
@CommandParameters(name = "heal", description = "Heal a player", usage = "/<command> <player>", aliases = {"h"})
public class HealCommand extends HexalonCommand<MyPlugin> 
{
    @Override
    public void build(LiteralArgumentBuilder<CommandSourceStack> root) 
    {
        root.then(argument("target", ArgumentTypes.player())
                .executes(executes(ctx -> 
                {
                    final Player target = player(ctx, "target");
                    target.setHealth(20);
                    msg(sender(ctx), "<green>Healed <name>.", Placeholder.unparsed("name", target.getName()));
                })));
    }
}
```

The permission is `<plugin name>.command.<command name>` (here `myplugin.command.heal`) unless you set
`permission` in the annotation. Override `canUse(sender)` for a command everyone may use, and guard its
sub-commands with `requires(...)`.

Register commands in `onEnable` with a `CommandLoader`:

```java
// find every HexalonCommand in a package of your plugin
new CommandLoader(this, "com.example.myplugin.commands").registerOn();

// or list them yourself, for commands that need constructor arguments
new CommandLoader(this).add(new ReloadCommand(this, config)).registerOn();
```

The type parameter is your plugin's main class, so `plugin` has your own type and its methods are available
directly, e.g. `plugin.getConfig()`. Use `HexalonCommand<JavaPlugin>` if you do not need them.

Found commands are created with a one-argument constructor that takes your plugin (declared as `MyPlugin` or
`Plugin`) if they have one, otherwise a no-argument one. A command that fails to load is logged and skipped.
`HexalonCommand` finds its plugin from its own class loader, so `protected final MyPlugin plugin` is available
without any constructor code.

#### Listeners

```java
public class JoinListener extends HexalonListener<MyPlugin> 
{
    @EventHandler
    public void onJoin(PlayerJoinEvent event) 
    {
        event.joinMessage(mmDeserialize("<green>Welcome, <name>!",
                Placeholder.unparsed("name", event.getPlayer().getName())));
    }
}

// onEnable
listeners = new ListenerLoader(this, "com.example.myplugin.listeners");
listeners.loadListeners();
// onDisable
listeners.unloadListeners();
```

A `HexalonListener` does nothing until it is registered, either by a `ListenerLoader` or by calling `register()`
yourself. It provides `plugin` (typed as your plugin, like `HexalonCommand`), `mmDeserialize(...)` and `runSync(...)`, which runs a task on the server thread.

#### Using the helpers without Hexalon on the server

The helpers are also published on their own as `me.gamingto12:hexalon-minecraft-api`. It has no Discord
dependency and is meant to be **shaded and relocated** into your plugin, so your plugin works on servers that
do not have Hexalon. (If you depend on `hexalon-api` instead, Hexalon must be installed: its jar provides the
classes at runtime, and without it your plugin fails with `NoClassDefFoundError`.)

Gradle (Kotlin DSL, with the Shadow plugin):

```kotlin
repositories {
    maven("https://gamingto12.me/maven")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.2.build.+")
    implementation("me.gamingto12:hexalon-minecraft-api:1.4.0")
}

tasks.shadowJar {
    // Required: gives your plugin a private copy, so it cannot clash with other plugins that shade it too.
    relocate("me.gamingto12.api.minecraft", "com.example.myplugin.libs.hexalon")
}
```

Maven (maven-shade-plugin):

```xml
<dependency>
    <groupId>me.gamingto12</groupId>
    <artifactId>hexalon-minecraft-api</artifactId>
    <version>1.4.0</version>
</dependency>

<plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-shade-plugin</artifactId>
    <configuration>
        <relocations>
            <relocation>
                <pattern>me.gamingto12.api.minecraft</pattern>
                <shadedPattern>com.example.myplugin.libs.hexalon</shadedPattern>
            </relocation>
        </relocations>
    </configuration>
</plugin>
```

Use `implementation` / the default `compile` scope here, never `compileOnly` / `provided`. Your code is
written the same way as above; only the dependency changes. Do not declare Hexalon in your `paper-plugin.yml`
unless you also use its Discord API.

## Compiling

You need JDK 25. Run `gradlew.bat clean build` on Windows or `./gradlew clean build` on macOS/Linux. The plugin
JAR is `build/libs/Hexalon.jar`.

## Contributing

Contributions are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md) for contribution guidelines.

## Issues

Report bugs and request features in the [GitHub issue tracker](https://github.com/gamingto12/Hexalon/issues).
Include relevant server and plugin logs when reporting a bug.
