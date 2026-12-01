package de.lightrixx.advancedsvc.command;

import de.lightrixx.advancedsvc.text.Nachrichten;
import de.lightrixx.advancedsvc.AdvancedSVCPlugin;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;

/** /advancedsvc kick &lt;Spieler&gt; [Grund] – entfernt den Spieler aus seiner aktuellen Voice-Gruppe. */
public final class KickCommand implements CommandExecutor, TabCompleter {

    private final AdvancedSVCPlugin plugin;

    public KickCommand(AdvancedSVCPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length < 1) {
            sender.sendMessage(Nachrichten.text("<red>Verwendung: /advancedsvc kick <Spieler> [Grund]"));
            return true;
        }
        if (plugin.voice().api() == null) {
            sender.sendMessage(Nachrichten.text(plugin.msg("no-voicechat")));
            return true;
        }
        OfflinePlayer target = plugin.resolve(args[0]);
        if (target == null) {
            sender.sendMessage(Nachrichten.text("<red>Spieler '{name}' ist auf diesem Server nicht bekannt.", Map.of("name", args[0])));
            return true;
        }
        Player onlineTarget = Bukkit.getPlayer(target.getUniqueId());
        if (onlineTarget != null && onlineTarget.hasPermission("advancedsvc.bypass")
                && !sender.hasPermission("advancedsvc.bypass") && !sender.equals(onlineTarget)) {
            sender.sendMessage(Nachrichten.text(plugin.msg("bypass-block", Map.of("target", args[0]))));
            return true;
        }

        String group = plugin.voice().currentGroupName(target.getUniqueId());
        String displayName = target.getName() != null ? target.getName() : plugin.cachedName(target.getUniqueId());
        if (group == null) {
            // Prüfen ob überhaupt eine Voice-Verbindung besteht
            if (plugin.voice().api().getConnectionOf(target.getUniqueId()) == null) {
                sender.sendMessage(Nachrichten.text(plugin.msg("not-connected")));
            } else {
                sender.sendMessage(Nachrichten.text(plugin.msg("kick-no-group", Map.of("target", displayName))));
            }
            return true;
        }

        String reason = args.length >= 2 ? join(args, 1) : plugin.defaultReason();
        boolean ok = plugin.voice().leaveGroup(target.getUniqueId());
        if (!ok) {
            sender.sendMessage(Nachrichten.text(plugin.msg("not-connected")));
            return true;
        }
        sender.sendMessage(Nachrichten.text(plugin.msg("kick-ok", Map.of("target", displayName, "group", group))));
        if (onlineTarget != null) {
            onlineTarget.sendMessage(Nachrichten.text(plugin.msg("kick-target", Map.of("group", group, "reason", reason))));
        }
        return true;
    }

    private String join(String[] args, int from) {
        StringBuilder sb = new StringBuilder();
        for (int i = from; i < args.length; i++) {
            if (i > from) {
                sb.append(' ');
            }
            sb.append(args[i]);
        }
        return sb.toString();
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return AdvancedSVCPlugin.completePlayers(args[0]);
        }
        return List.of();
    }
}
