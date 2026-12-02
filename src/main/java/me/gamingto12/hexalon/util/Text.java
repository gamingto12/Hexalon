package me.gamingto12.hexalon.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

public final class Text
{
    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();
    private static final PlainTextComponentSerializer PLAIN_TEXT = PlainTextComponentSerializer.plainText();

    private Text()
    {
    }

    public static Component mm(String format, TagResolver... resolvers)
    {
        return MINI_MESSAGE.deserialize(format, resolvers);
    }

    public static String plainText(Component input)
    {
        return PLAIN_TEXT.serialize(input);
    }
}