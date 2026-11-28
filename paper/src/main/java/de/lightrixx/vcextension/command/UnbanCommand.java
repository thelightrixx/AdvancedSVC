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
            sender.sendMessage(Nachrichten.text("<red>Spieler '{name}' ist auf diesem Server nicht bekannt.", Map.of("name", args[0])));
            return true;
        }
        boolean ok;
        try {
            ok = plugin.bans().unban(target.getUniqueId());
        } catch (IllegalStateException failure) {
            sender.sendMessage(Nachrichten.text("<red>Der Voice-Ban konnte nicht gespeichert werden und bleibt aktiv. Details stehen im Serverlog."));
            return true;
        }
        String name = target.getName() != null ? target.getName() : plugin.cachedName(target.getUniqueId());
        if (!ok) {
            sender.sendMessage(Nachrichten.text("<yellow>{name} hat keinen Voice-Ban.", Map.of("name", name)));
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
