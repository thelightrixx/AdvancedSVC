package de.lightrixx.advancedsvc.command;

import de.lightrixx.advancedsvc.text.Nachrichten;
import de.lightrixx.advancedsvc.AdvancedSVCPlugin;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.List;
import java.util.Map;

/** /advancedsvc unban &lt;Spieler&gt; */
public final class UnbanCommand implements CommandExecutor, TabCompleter {

    private final AdvancedSVCPlugin plugin;

    public UnbanCommand(AdvancedSVCPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length != 1) {
            sender.sendMessage(Nachrichten.text("<red>Verwendung: /advancedsvc unban <Spieler>"));
            return true;
        }
        OfflinePlayer target = plugin.resolve(args[0]);
        if (target == null) {
            sender.sendMessage(Nachrichten.text("<red>Spieler '{name}' ist auf diesem Server nicht bekannt.", Map.of("name", args[0])));
            return true;
        }
        String name = target.getName() != null ? target.getName() : plugin.cachedName(target.getUniqueId());
        var expected = plugin.bans().get(target.getUniqueId());
        String actor = sender.getName();
        plugin.speichern(sender, () -> plugin.bans().unban(target.getUniqueId(), actor, expected), ok -> {
            if (ok) sender.sendMessage(plugin.msg("unban-ok", Map.of("target", name)));
            else sender.sendMessage(plugin.msg("not-banned", Map.of("player", name)));
        });
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return AdvancedSVCPlugin.completePlayers(args[0]);
        }
        return List.of();
    }
}
