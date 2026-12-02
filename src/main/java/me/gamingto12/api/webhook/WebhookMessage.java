package me.gamingto12.api.webhook;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * A message posted through a webhook under a custom identity.
 *
 * @param username  display name shown in Discord (sanitised to Discord's rules before sending)
 * @param avatarUrl URL of the avatar image, or {@code null} for the webhook's default avatar
 * @param content   message text; mentions are always suppressed
 */
public record WebhookMessage(String username, @Nullable String avatarUrl, String content)
{
    public WebhookMessage
    {
        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(content, "content");
    }
}