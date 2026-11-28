package de.lightrixx.vcextension.command;

import de.lightrixx.vcextension.text.Nachrichten;
import de.lightrixx.vcextension.VcExtensionPlugin;
import de.maxhenkel.voicechat.api.Group;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** /vc-unmute &lt;Spieler&gt; [Gruppenname|everywhere|all] – Standard: all. */
public final class UnmuteCommand implements CommandExecutor, TabCompleter {

    private final VcExtensionPlugin plugin;

    public UnmuteCommand(VcExtensionPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length < 1) {
            sender.sendMessage(Nachrichten.text("<red>Benutzung: /vc-unmute <Spieler> [Gruppenname|everywhere|all]"));
            return true;
        }
        OfflinePlayer target = plugin.resolve(args[0]);
        if (target == null) {
            sender.sendMessage(Nachrichten.text("<red>Spieler '{name}' ist auf diesem Server nicht bekannt.", Map.of("name", args[0])));
            return true;
        }
        String scope = args.length >= 2 ? args[1] : "all";
        boolean ok;
        String scopeDisplay;
        try {
            if (scope.equalsIgnoreCase("all")) {
                ok = plugin.mutes().unmuteAll(target.getUniqueId());
                scopeDisplay = "überall/alle Gruppen";
            } else {
                ok = plugin.mutes().unmute(target.getUniqueId(), scope);
                scopeDisplay = scope.equalsIgnoreCase("everywhere") ? "überall" : scope;
            }
        } catch (IllegalStateException failure) {
            sender.sendMessage(Nachrichten.text("<red>Der Mute konnte nicht gespeichert werden und bleibt aktiv. Details stehen im Serverlog."));
            return true;
        }
        if (!ok) {
            String name = target.getName() != null ? target.getName() : args[0];
            sender.sendMessage(Nachrichten.text("<yellow>{name} ist hier nicht stummgeschaltet.", Map.of("name", name)));
            return true;
        }
        String name = target.getName() != null ? target.getName() : plugin.cachedName(target.getUniqueId());
        sender.sendMessage(Nachrichten.text(plugin.msg("unmute-ok", Map.of("target", name, "scope", scopeDisplay))));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return VcExtensionPlugin.completePlayers(args[0]);
        }
        if (args.length == 2) {
            List<String> out = new ArrayList<>();
            String low = args[1].toLowerCase(Locale.ROOT);
            for (String c : List.of("all", "everywhere")) {
                if (c.startsWith(low)) {
                    out.add(c);
                }
            }
            VoicechatServerApi api = plugin.voice().api();
            if (api != null) {
                for (Group g : api.getGroups()) {
                    if (g.getName().toLowerCase(Locale.ROOT).startsWith(low)) {
                        out.add(g.getName());
                    }
                }
            }
            return out;
        }
        return List.of();
    }
}
