package me.gamingto12.hexalon.minecraft;

import me.gamingto12.api.minecraft.command.HexalonCommand;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import io.papermc.paper.command.brigadier.CommandSourceStack;
import me.gamingto12.api.minecraft.command.annotation.CommandParameters;
import me.gamingto12.hexalon.Hexalon;
import me.gamingto12.hexalon.link.LinkService;
import me.gamingto12.hexalon.util.Text;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

@CommandParameters(name = "link", description = "Link your Minecraft account to Discord")
public final class LinkCMD extends HexalonCommand<Hexalon>
{
    private final LinkService links;

    public LinkCMD(Hexalon hexalon, LinkService links)
    {
        super(hexalon);
        this.links = links;
    }

    /** Anyone may link their own account. */
    @Override
    public boolean canUse(CommandSender sender)
    {
        return true;
    }

    @Override
    public void build(LiteralArgumentBuilder<CommandSourceStack> root)
    {
        root.executes(executes(ctx -> link(sender(ctx))));
    }

    private void link(CommandSender sender)
    {
        if (!(sender instanceof Player player))
        {
            sender.sendMessage(Text.mm("<red>Only players can link an account."));
            return;
        }

        links.byMinecraft(player.getUniqueId()).ifPresentOrElse(
                account -> player.sendMessage(Text.mm(
                        "<gray>You are linked to the Discord user <white><name></white>. Use <white>/unlink</white> to remove the link.",
                        Placeholder.unparsed("name", account.discordName()))),
                () ->
                {
                    String code = links.createCode(player.getUniqueId());
                    msg(sender,
                            "<gray>Your link code is <click:copy_to_clipboard:'<code>'><hover:show_text:'Click to copy'>"
                                    + "<aqua><bold><code></bold></aqua></hover></click><gray>. In Discord, run "
                                    + "<white>/link code:<code></white> within <minutes> minutes.",
                            Placeholder.parsed("code", code),
                            Placeholder.parsed("minutes", Integer.toString(links.codeMinutes())));
                });
    }
}
