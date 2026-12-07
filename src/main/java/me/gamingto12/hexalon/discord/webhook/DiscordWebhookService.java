package me.gamingto12.hexalon.discord.webhook;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.regex.Pattern;

import org.bukkit.entity.Player;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import discord4j.common.util.Snowflake;
import me.gamingto12.api.discord.DiscordChannels;
import me.gamingto12.api.webhook.WebhookMessage;
import me.gamingto12.api.webhook.WebhookService;
import me.gamingto12.hexalon.config.HexalonConfig;
import me.gamingto12.hexalon.config.Settings;
import me.gamingto12.hexalon.util.DiscordText;
import me.gamingto12.hexalon.util.PlayerNames;
import me.gamingto12.hexalon.util.Placeholders;

/**
 * Delivers messages through Discord webhooks.
 *
 * <p>Requests go straight to Discord's HTTP API on a single worker thread, which keeps messages in
 * order and lets this class honour rate limits itself. The webhook for a channel is either the
 * configured {@code chat.webhook.url} or one found or created with the bot token and then cached.
 */
public final class DiscordWebhookService implements WebhookService, AutoCloseable
{
    private static final String API = "https://discord.com/api/v10";
    private static final Pattern WEBHOOK_URL = Pattern.compile(
            "^https://(?:[a-z]+\\.)?discord(?:app)?\\.com/api/(?:v\\d+/)?webhooks/\\d+/[\\w-]+/?$");
    private static final int MAX_RATE_LIMIT_RETRIES = 3;
    private static final long MAX_RETRY_DELAY_MILLIS = 10_000;

    private final HexalonConfig config;
    private final DiscordChannels channels;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(task ->
    {
        Thread thread = new Thread(task, "Hexalon-Webhook");
        thread.setDaemon(true);
        return thread;
    });
    // Only touched from the worker thread.
    private final Map<String, URI> resolved = new HashMap<>();
    private volatile boolean cacheCleared;

    public DiscordWebhookService(HexalonConfig config, DiscordChannels channels)
    {
        this.config = config;
        this.channels = channels;
    }

    @Override
    public boolean isEnabled()
    {
        return config.settings().chat().webhook().enabled();
    }

    @Override
    public CompletableFuture<Void> sendAsPlayer(String channel, Player player, String content)
    {
        return send(channel, identityFor(player, content));
    }

    /** Builds the webhook identity (username and avatar) for a player from the configuration. */
    WebhookMessage identityFor(Player player, String content)
    {
        Settings.Chat chat = config.settings().chat();
        PlayerNames names = PlayerNames.of(player);

        String username = Placeholders.apply(chat.webhook().usernameFormat(), Map.of(
                "name", names.preferred(chat.useDisplayName()),
                "username", names.username(),
                "displayname", names.displayName()));

        String avatarTemplate = chat.webhook().avatarUrl();
        String avatar = avatarTemplate.isBlank() ? null : Placeholders.apply(avatarTemplate, Map.of(
                "uuid", player.getUniqueId().toString(),
                "name", URLEncoder.encode(names.username(), StandardCharsets.UTF_8)));

        return new WebhookMessage(
                DiscordText.sanitizeWebhookUsername(username, names.username()), avatar, content);
    }

    @Override
    public CompletableFuture<Void> send(String channel, WebhookMessage message)
    {
        String channelName = channel.toLowerCase(Locale.ROOT);
        try
        {
            return CompletableFuture.runAsync(() ->
            {
                try
                {
                    deliver(channelName, message);
                }
                catch (IOException error)
                {
                    throw new CompletionException(error);
                }
                catch (InterruptedException error)
                {
                    Thread.currentThread().interrupt();
                    throw new CompletionException(error);
                }
            }, worker);
        }
        catch (RejectedExecutionException error)
        {
            return CompletableFuture.failedFuture(error);
        }
    }

    /** Forgets cached webhooks so the next message re-reads the configuration. */
    public void invalidateCache()
    {
        cacheCleared = true;
    }

    @Override
    public void close()
    {
        worker.shutdownNow();
    }

    // ---- worker-thread internals ------------------------------------------------------------

    private void deliver(String channel, WebhookMessage message) throws IOException, InterruptedException {
        if (cacheCleared)
        {
            resolved.clear();
            cacheCleared = false;
        }

        URI webhook = resolved.get(channel);
        if (webhook == null)
        {
            webhook = resolveWebhook(channel);
            resolved.put(channel, webhook);
        }

        JsonObject body = new JsonObject();
        body.addProperty("username", message.username());
        if (message.avatarUrl() != null && !message.avatarUrl().isBlank())
            body.addProperty("avatar_url", message.avatarUrl());
        body.addProperty("content", DiscordText.truncate(message.content(), DiscordText.MAX_MESSAGE_LENGTH));
        JsonObject mentions = new JsonObject();
        mentions.add("parse", new JsonArray()); // never ping anyone from in-game text
        body.add("allowed_mentions", mentions);

        HttpResponse<String> response = execute(HttpRequest.newBuilder(webhook)
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8)));

        int status = response.statusCode();
        if (status >= 200 && status < 300)
            return;

        if (status == 401 || status == 404)
            resolved.remove(channel); // webhook was deleted or its token changed; look it up again
        throw new IOException("Discord rejected the webhook message (HTTP " + status + "): "
                + DiscordText.truncate(response.body(), 200));
    }

    private URI resolveWebhook(String channel) throws IOException, InterruptedException
    {
        Settings settings = config.settings();
        String configured = settings.chat().webhook().url();
        if (!configured.isBlank() && channel.equals(settings.chat().channel()))
        {
            if (!WEBHOOK_URL.matcher(configured).matches())
                throw new IOException("chat.webhook.url is not a valid Discord webhook URL");
            return URI.create(configured.replaceAll("/$", ""));
        }

        Optional<Snowflake> channelId = channels.id(channel);
        if (channelId.isEmpty())
            throw new IOException("Channel '" + channel + "' is not configured under discord.channels");
        return findOrCreateWebhook(channelId.get().asString(), settings.chat().webhook().name());
    }

    private URI findOrCreateWebhook(String channelId, String name) throws IOException, InterruptedException
    {
        HttpResponse<String> list = execute(botRequest("/channels/" + channelId + "/webhooks").GET());
        if (list.statusCode() == 403)
            throw missingPermission(channelId);
        if (list.statusCode() != 200)
            throw new IOException("Could not list webhooks (HTTP " + list.statusCode() + ")");

        for (JsonElement element : JsonParser.parseString(list.body()).getAsJsonArray())
        {
            JsonObject webhook = element.getAsJsonObject();
            boolean usable = webhook.has("token") && !webhook.get("token").isJsonNull();
            boolean named = webhook.has("name") && !webhook.get("name").isJsonNull()
                    && name.equals(webhook.get("name").getAsString());
            if (usable && named)
                return webhookUri(webhook);
        }

        JsonObject request = new JsonObject();
        request.addProperty("name", name);
        HttpResponse<String> created = execute(botRequest("/channels/" + channelId + "/webhooks")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(request.toString(), StandardCharsets.UTF_8)));
        if (created.statusCode() == 403)
            throw missingPermission(channelId);
        if (created.statusCode() != 200 && created.statusCode() != 201)
            throw new IOException("Could not create a webhook (HTTP " + created.statusCode() + ")");
        return webhookUri(JsonParser.parseString(created.body()).getAsJsonObject());
    }

    private static IOException missingPermission(String channelId)
    {
        return new IOException("The bot needs the 'Manage Webhooks' permission in channel " + channelId
                + " (or set chat.webhook.url)");
    }

    private static URI webhookUri(JsonObject webhook)
    {
        return URI.create(API + "/webhooks/" + webhook.get("id").getAsString()
                + "/" + webhook.get("token").getAsString());
    }

    private HttpRequest.Builder botRequest(String path)
    {
        return HttpRequest.newBuilder(URI.create(API + path))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", "Bot " + config.settings().discord().token())
                .header("User-Agent", "DiscordBot (https://gamingto12.me, 1)");
    }

    /** Sends the request, waiting out Discord rate limits (HTTP 429) a few times before giving up. */
    private HttpResponse<String> execute(HttpRequest.Builder builder) throws IOException, InterruptedException
    {
        HttpRequest request = builder.build();
        for (int attempt = 0; ; attempt++)
        {
            HttpResponse<String> response = http.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 429 || attempt >= MAX_RATE_LIMIT_RETRIES)
                return response;
            Thread.sleep(retryDelayMillis(response));
        }
    }

    private static long retryDelayMillis(HttpResponse<String> response)
    {
        double seconds = 1.0;
        try
        {
            JsonObject body = JsonParser.parseString(response.body()).getAsJsonObject();
            if (body.has("retry_after"))
                seconds = body.get("retry_after").getAsDouble();
        }
        catch (RuntimeException ignored)
        {
            // fall back to one second
        }
        return Math.min(MAX_RETRY_DELAY_MILLIS, (long) (seconds * 1000) + 50);
    }
}
