package me.gamingto12.hexalon.discord;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

import discord4j.common.util.Snowflake;
import discord4j.core.GatewayDiscordClient;
import discord4j.core.object.entity.Message;
import discord4j.core.object.entity.channel.MessageChannel;
import discord4j.core.spec.MessageCreateSpec;
import discord4j.rest.util.AllowedMentions;
import me.gamingto12.api.discord.DiscordChannels;
import me.gamingto12.hexalon.config.HexalonConfig;
import me.gamingto12.hexalon.util.DiscordText;
import reactor.core.publisher.Mono;

/** {@link DiscordChannels} backed by the {@code discord.channels} config section. */
final class ChannelRegistry implements DiscordChannels
{
    private final HexalonConfig config;
    private final Supplier<Optional<GatewayDiscordClient>> client;

    ChannelRegistry(HexalonConfig config, Supplier<Optional<GatewayDiscordClient>> client)
    {
        this.config = config;
        this.client = client;
    }

    private Map<String, String> configured()
    {
        return config.settings().discord().channels();
    }

    @Override
    public Set<String> names()
    {
        return configured().keySet();
    }

    @Override
    public Optional<Snowflake> id(String name)
    {
        String raw = configured().get(name.toLowerCase(Locale.ROOT));
        if (raw == null)
            return Optional.empty();
        try
        {
            return Optional.of(Snowflake.of(raw));
        }
        catch (NumberFormatException error)
        {
            return Optional.empty();
        }
    }

    @Override
    public Optional<String> nameOf(Snowflake id)
    {
        String raw = id.asString();
        return configured().entrySet().stream()
                .filter(entry -> entry.getValue().equals(raw))
                .map(Map.Entry::getKey)
                .findFirst();
    }

    @Override
    public Mono<MessageChannel> get(String name)
    {
        Optional<GatewayDiscordClient> gateway = client.get();
        Optional<Snowflake> id = id(name);
        if (gateway.isEmpty() || id.isEmpty())
            return Mono.empty();
        return gateway.get().getChannelById(id.get()).ofType(MessageChannel.class);
    }

    @Override
    public Mono<Message> send(String name, String content)
    {
        MessageCreateSpec spec = MessageCreateSpec.builder()
                .content(DiscordText.truncate(content, DiscordText.MAX_MESSAGE_LENGTH))
                .allowedMentions(AllowedMentions.suppressAll())
                .build();
        return get(name).flatMap(channel -> channel.createMessage(spec));
    }
}