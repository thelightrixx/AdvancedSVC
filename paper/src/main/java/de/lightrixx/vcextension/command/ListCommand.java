package de.lightrixx.vcextension.command;

import de.lightrixx.vcextension.text.Nachrichten;
import de.lightrixx.vcextension.VcExtensionPlugin;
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

/** /vc-list – zeigt alle aktiven Voice-Gruppen mit Mitgliedern. */
public final class ListCommand implements CommandExecutor, TabCompleter {

    private final VcExtensionPlugin plugin;

    public ListCommand(VcExtensionPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        VoicechatServerApi api = plugin.voice().api();
        if (api == null) {
            sender.sendMessage(Nachrichten.text(plugin.msg("no-voicechat")));
            return true;
        }
        Collection<Group> groups = api.getGroups();
        if (groups.isEmpty()) {
            sender.sendMessage(Nachrichten.text("<gray>Aktuell gibt es keine aktiven Voice-Gruppen."));
            return true;
        }
        sender.sendMessage(Nachrichten.text("<dark_gray><strikethrough>-----<reset> <aqua>Voice-Gruppen (" + groups.size() + ") <dark_gray><strikethrough>-----"));
        for (Group g : groups) {
            StringBuilder members = new StringBuilder();
            int count = 0;
            for (Player p : plugin.getServer().getOnlinePlayers()) {
                String current = plugin.voice().currentGroupName(p.getUniqueId());
                if (current != null && current.equalsIgnoreCase(g.getName())) {
                    if (count > 0) {
                        members.append(", ");
                    }
                    members.append(p.getName());
                    count++;
                }
            }
            String flags = "";
            if (g.isPersistent()) {
                flags += " <dark_gray>[<gray>P<dark_gray>]";
            }
            if (g.hasPassword()) {
                flags += " <dark_gray>[<gold>🔒<dark_gray>]";
            }
            sender.sendMessage(Nachrichten.text("<aqua>• <yellow>{group} <gray>({count})" + flags, Map.of("group", g.getName(), "count", Integer.toString(count))));
            if (count > 0) {
                sender.sendMessage(Nachrichten.text("<dark_gray>  └ <yellow>{members}", Map.of("members", members.toString())));
            }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return List.of();
    }
}
