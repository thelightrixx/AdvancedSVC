package de.lightrixx.advancedsvc.command;

import de.lightrixx.advancedsvc.text.Nachrichten;
import de.lightrixx.advancedsvc.AdvancedSVCPlugin;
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

/** /advancedsvc unmute &lt;Spieler&gt; [Gruppenname|everywhere|all] – Standard: all. */
public final class UnmuteCommand implements CommandExecutor, TabCompleter {

    private final AdvancedSVCPlugin plugin;

    public UnmuteCommand(AdvancedSVCPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length < 1) {
            sender.sendMessage(Nachrichten.text("<red>Verwendung: /advancedsvc unmute <Spieler> [Gruppenname|everywhere|all]"));
            return true;
        }
        OfflinePlayer target = plugin.resolve(args[0]);
        if (target == null) {
            sender.sendMessage(Nachrichten.text("<red>Spieler '{name}' ist auf diesem Server nicht bekannt.", Map.of("name", args[0])));
            return true;
        }
        String scope;
        try {
            if (args.length == 1) scope = "all";
            else if (args[1].startsWith("\"")) {
                var group = de.lightrixx.advancedsvc.util.GruppenArgument.lesen(args, 1);
                if (group.danach() != args.length) throw new IllegalArgumentException("Zusätzliche Argumente");
                scope = group.name();
            } else scope = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length));
        } catch (IllegalArgumentException failure) { sender.sendMessage(plugin.msg("group-syntax")); return true; }
        String name = target.getName() != null ? target.getName() : plugin.cachedName(target.getUniqueId());
        String display = scope.equalsIgnoreCase("all") ? "überall/alle Gruppen" : scope;
        String actor = sender.getName();
        var expected = plugin.mutes().get(target.getUniqueId());
        plugin.speichern(sender, () -> plugin.mutes().unmute(target.getUniqueId(), scope, actor, expected), ok -> {
            if (ok) sender.sendMessage(plugin.msg("unmute-ok", Map.of("target", name, "scope", display)));
            else sender.sendMessage(plugin.msg("not-muted", Map.of("player", name)));
        });
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return AdvancedSVCPlugin.completePlayers(args[0]);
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
                        out.add(de.lightrixx.advancedsvc.util.GruppenArgument.vervollstaendigen(g.getName()));
                    }
                }
            }
            return out;
        }
        return List.of();
    }
}
