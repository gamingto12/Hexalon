package me.gamingto12.api.webhook;

import java.util.concurrent.CompletableFuture;

import org.bukkit.entity.Player;

/**
 * Posts messages to Discord through a channel webhook, so each message can carry its own name and
 * avatar. The webhook is taken from {@code chat.webhook.url} or created automatically (the bot then
 * needs the <em>Manage Webhooks</em> permission in that channel).
 *
 * <p>Messages are delivered in the order they are submitted. The returned futures complete
 * exceptionally if delivery fails, so callers can fall back to a normal message.
 */
public interface WebhookService
{
    /** @return whether {@code chat.webhook.enabled} is set in the configuration. */
    boolean isEnabled();

    /** Sends a message to the named channel using the given identity. */
    CompletableFuture<Void> send(String channel, WebhookMessage message);

    /**
     * Sends {@code content} as {@code player}, using the configured username format, display-name
     * setting and avatar (the player's skin head by default).
     */
    CompletableFuture<Void> sendAsPlayer(String channel, Player player, String content);
}