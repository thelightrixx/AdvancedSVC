package de.lightrixx.advancedsvc.command;

import de.lightrixx.advancedsvc.text.Nachrichten;
import de.lightrixx.advancedsvc.AdvancedSVCPlugin;
import de.maxhenkel.voicechat.api.Group;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** /advancedsvc adminjoin <Gruppenname> – tritt jeder Gruppe bei, Passwort wird serverseitig umgangen. */
public final class AdminjoinCommand implements CommandExecutor, TabCompleter {

    private final AdvancedSVCPlugin plugin;

    public AdminjoinCommand(AdvancedSVCPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Nachrichten.text("<red>Dieser Befehl ist nur für Spieler."));
            return true;
        }
        if (args.length == 0) {
            player.sendMessage(Nachrichten.text("<red>Verwendung: /advancedsvc adminjoin <Gruppenname>"));
            return true;
        }
        VoicechatServerApi api = plugin.voice().api();
        if (api == null) {
            player.sendMessage(Nachrichten.text(plugin.msg("no-voicechat")));
            return true;
        }
        String groupName = String.join(" ", args).trim();
        Group group = plugin.voice().findGroup(groupName);
        if (group == null) {
            player.sendMessage(Nachrichten.text(plugin.msg("no-group")));
            return true;
        }
        // Selbst gebannt? Dann kein Beitritt (außer Bypass).
        if (plugin.bans().isBanned(player.getUniqueId()) && !player.hasPermission("advancedsvc.bypass")) {
            player.sendMessage(Nachrichten.text("<red>Du bist vom VoiceChat gebannt und kannst keiner Gruppe beitreten."));
            return true;
        }
        String current = plugin.voice().currentGroupName(player.getUniqueId());
        if (current != null && current.equalsIgnoreCase(group.getName())) {
            player.sendMessage(Nachrichten.text(plugin.msg("already-in-group")));
            return true;
        }
        boolean ok = plugin.voice().joinGroup(player.getUniqueId(), group);
        if (!ok) {
            player.sendMessage(Nachrichten.text(plugin.msg("not-connected")));
            return true;
        }
        player.sendMessage(Nachrichten.text(plugin.msg("adminjoin-ok", Map.of("group", group.getName()))));
        // Gruppenmitglieder informieren
        var notice = plugin.msg("adminjoin-ok-target", Map.of("admin", player.getName(), "group", group.getName()));
        for (Player online : plugin.getServer().getOnlinePlayers()) {
            if (online.equals(player)) {
                continue;
            }
            String g = plugin.voice().currentGroupName(online.getUniqueId());
            if (g != null && g.equalsIgnoreCase(group.getName())) {
                online.sendMessage(Nachrichten.text(notice));
            }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        VoicechatServerApi api = plugin.voice().api();
        if (api == null) {
            return List.of();
        }
        String prefix = String.join(" ", args).toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (Group g : api.getGroups()) {
            if (g.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                out.add(g.getName());
            }
        }
        return out;
    }
}
