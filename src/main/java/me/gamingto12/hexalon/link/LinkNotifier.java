package me.gamingto12.hexalon.link;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import me.gamingto12.api.event.AccountLinkedEvent;
import me.gamingto12.api.event.AccountUnlinkedEvent;
import me.gamingto12.api.event.Subscribe;
import me.gamingto12.api.link.LinkedAccount;
import me.gamingto12.hexalon.util.Text;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

/** Tells a player in game when their account was linked or unlinked from Discord. */
public final class LinkNotifier
{
    private final Plugin plugin;

    public LinkNotifier(Plugin plugin)
    {
        this.plugin = plugin;
    }

    @Subscribe
    public void onLinked(AccountLinkedEvent event)
    {
        final LinkedAccount account = event.getAccount();
        tell(account, "<green>Your account is now linked to the Discord user <white><name></white>.", account.discordName());
    }

    @Subscribe
    public void onUnlinked(AccountUnlinkedEvent event)
    {
        final LinkedAccount account = event.getAccount();
        tell(account, "<yellow>Your account is no longer linked to the Discord user <white><name></white>.", account.discordName());
    }

    /** Events can arrive on a Discord thread, so the message is sent from the server thread. */
    private void tell(LinkedAccount account, String format, String name)
    {
        if (!plugin.isEnabled())
            return;

        Bukkit.getScheduler().runTask(plugin, () ->
        {
            Player player = Bukkit.getPlayer(account.minecraftId());
            if (player != null)
                player.sendMessage(Text.mm(format, Placeholder.unparsed("name", name)));
        });
    }
}
