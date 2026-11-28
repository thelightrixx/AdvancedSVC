package de.lightrixx.vcextension.command;

import de.lightrixx.vcextension.text.Nachrichten;
import de.lightrixx.vcextension.VcExtensionPlugin;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.List;
import java.util.Map;

/** /vc-unban &lt;Spieler&gt; */
public final class UnbanCommand implements CommandExecutor, TabCompleter {

    private final VcExtensionPlugin plugin;

    public UnbanCommand(VcExtensionPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length < 1) {
            sender.sendMessage(Nachrichten.text("<red>Benutzung: /vc-unban <Spieler>"));
            return true;
        }
        OfflinePlayer target = plugin.resolve(args[0]);
        if (target == null) {
            sender.sendMessage(Nachrichten.text("<red>Spieler '" + args[0] + "' wurde noch nie gesehen."));
            return true;
        }
        boolean ok = plugin.bans().unban(target.getUniqueId());
        String name = target.getName() != null ? target.getName() : plugin.cachedName(target.getUniqueId());
        if (!ok) {
            sender.sendMessage(Nachrichten.text("<yellow>" + name + " ist nicht vom VoiceChat gebannt."));
            return true;
        }
        sender.sendMessage(Nachrichten.text(plugin.msg("unban-ok", Map.of("target", name))));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return VcExtensionPlugin.completePlayers(args[0]);
        }
        return List.of();
    }
}
