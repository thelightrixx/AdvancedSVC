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

import java.util.Collection;
import java.util.List;
import java.util.Map;

/** /advancedsvc list – zeigt alle aktiven Voice-Gruppen mit Mitgliedern. */
public final class ListCommand implements CommandExecutor, TabCompleter {

    private final AdvancedSVCPlugin plugin;

    public ListCommand(AdvancedSVCPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        VoicechatServerApi api = plugin.voice().api();
        if (api == null) {
            sender.sendMessage(Nachrichten.text(plugin.msg("no-voicechat")));
            return true;
        }
        int page;
        try { page = args.length == 0 ? 1 : Integer.parseInt(args[0]); }
        catch (NumberFormatException failure) { sender.sendMessage(plugin.msg("groups-syntax")); return true; }
        var groups = api.getGroups().stream().sorted(java.util.Comparator.comparing(Group::getName, String.CASE_INSENSITIVE_ORDER).thenComparing(Group::getId)).toList();
        int pages = Math.max(1, (groups.size() + 9) / 10);
        if (args.length > 1 || page < 1 || page > pages) { sender.sendMessage(plugin.msg("groups-syntax")); return true; }
        var selected = groups.subList((page - 1) * 10, Math.min(page * 10, groups.size()));
        var members = new java.util.HashMap<java.util.UUID, java.util.List<String>>();
        var counts = new java.util.HashMap<java.util.UUID, Integer>();
        selected.forEach(g -> members.put(g.getId(), new java.util.ArrayList<>()));
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            var connection = api.getConnectionOf(player.getUniqueId());
            var group = connection == null ? null : connection.getGroup();
            if (group == null || !members.containsKey(group.getId())) continue;
            counts.merge(group.getId(), 1, Integer::sum);
            var names = members.get(group.getId()); if (names.size() < 20) names.add(player.getName());
        }
        sender.sendMessage(plugin.msg("groups-title", Map.of("count", String.valueOf(groups.size()), "page", String.valueOf(page), "pages", String.valueOf(pages))));
        for (var group : selected) {
            var names = members.get(group.getId()); names.sort(String.CASE_INSENSITIVE_ORDER);
            int count = counts.getOrDefault(group.getId(), 0);
            sender.sendMessage(plugin.msg("groups-row", Map.of("group", group.getName(), "id", group.getId().toString(), "count", String.valueOf(count),
                    "persistent", group.isPersistent() ? "ja" : "nein", "password", group.hasPassword() ? "ja" : "nein",
                    "members", names.isEmpty() ? "keine" : String.join(", ", names) + (count > 20 ? " …" : ""))));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return List.of();
    }
}
