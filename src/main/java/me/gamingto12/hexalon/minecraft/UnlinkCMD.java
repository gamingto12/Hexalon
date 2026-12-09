package me.gamingto12.hexalon.minecraft;

import java.util.UUID;

import me.gamingto12.api.minecraft.command.HexalonCommand;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import io.papermc.paper.command.brigadier.CommandSourceStack;
import me.gamingto12.api.minecraft.command.annotation.CommandParameters;
import me.gamingto12.hexalon.Hexalon;
import me.gamingto12.hexalon.link.LinkService;
import me.gamingto12.hexalon.util.Text;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

@CommandParameters(name = "unlink", description = "Remove the link between your Minecraft and Discord accounts",
        usage = "/<command> [player]")
public final class UnlinkCMD extends HexalonCommand<Hexalon>
{
    private final LinkService links;

    public UnlinkCMD(Hexalon hexalon, LinkService links)
    {
        super(hexalon);
        this.links = links;
    }

    @Override
    public boolean canUse(CommandSender sender)
    {
        return true;
    }

    @Override
    public void build(LiteralArgumentBuilder<CommandSourceStack> root)
    {
        root.executes(executes(ctx -> unlinkSelf(sender(ctx))));
        root.then(argument("player", StringArgumentType.word())
                .requires(source -> source.getSender().hasPermission(ADMIN_PERMISSION))
                .executes(executes(ctx -> unlinkOther(sender(ctx), StringArgumentType.getString(ctx, "player")))));
    }

    private void unlinkSelf(CommandSender sender)
    {
        if (!(sender instanceof Player player))
        {
            sender.sendMessage(Text.mm("<red>Console: use <white>/unlink \\<player></white>."));
            return;
        }

        // The player is told by LinkNotifier, which reacts to the unlink event.
        if (!links.unlink(player.getUniqueId()))
            player.sendMessage(Text.mm("<red>Your account is not linked to Discord."));
    }

    private void unlinkOther(CommandSender sender, String name)
    {
        OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(name);
        UUID id = target == null ? null : target.getUniqueId();
        if (id == null || !links.unlink(id))
        {
            sender.sendMessage(Text.mm("<red><name> has no linked account.", Placeholder.unparsed("name", name)));
            return;
        }
        sender.sendMessage(Text.mm("<green>Unlinked <white><name></white>.", Placeholder.unparsed("name", name)));
    }
}
