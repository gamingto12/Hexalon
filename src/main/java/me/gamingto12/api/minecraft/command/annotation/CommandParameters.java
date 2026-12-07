package me.gamingto12.api.minecraft.command.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import me.gamingto12.api.minecraft.command.HexalonCommand;

/**
 * Describes a {@link HexalonCommand}: its name, description, usage, permission and aliases. It is required on every
 * command, because the loader constructs commands without arguments and has no other way to learn this.
 */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface CommandParameters
{
    /** The name of the command, without the slash. */
    String name();

    /** The command's description, shown in help listings. */
    String description();

    /**
     * The command's usage. {@code <command>} is replaced with the command name, so the same text works for every
     * alias.
     */
    String usage() default "/<command>";

    /**
     * The permission node required to use the command. When left blank it is
     * {@code <plugin name, lower case>.command.<command name>}, for example {@code myplugin.command.heal}.
     */
    String permission() default "";

    /** Other names for the command. */
    String[] aliases() default {};
}
