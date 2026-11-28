package de.lightrixx.vcextension.command;

import de.lightrixx.vcextension.text.Nachrichten;
import de.lightrixx.vcextension.VcExtensionPlugin;
import de.lightrixx.vcextension.store.MuteStore;
import de.lightrixx.vcextension.util.DurationFormat;
import de.lightrixx.vcextension.util.TimeParser;
import de.maxhenkel.voicechat.api.Group;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * /vc-mute &lt;Spieler&gt; &lt;Gruppenname|everywhere&gt; [Dauer] [Grund]
 * Ohne Dauer = permanent bis /vc-unmute. Dauer-Formate: 30s, 10m, 2h, 7d, 1w, 1mo, 1y, perm.
 */
public final class MuteCommand implements CommandExecutor, TabCompleter {

    private final VcExtensionPlugin plugin;

    public MuteCommand(VcExtensionPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(Nachrichten.text("<red>Benutzung: /vc-mute <Spieler> <Gruppenname|everywhere> [Dauer] [Grund]"));
            return true;
        }
        OfflinePlayer target = plugin.resolve(args[0]);
        if (target == null) {
            sender.sendMessage(Nachrichten.text("<red>Spieler '" + args[0] + "' wurde noch nie gesehen."));
            return true;
        }
        plugin.remember(target.getUniqueId(), target.getName() != null ? target.getName() : args[0]);

        // Bypass-Schutz
        Player onlineTarget = Bukkit.getPlayer(target.getUniqueId());
        if (onlineTarget != null && onlineTarget.hasPermission("vc-extension.bypass")
                && !sender.hasPermission("vc-extension.bypass") && !sender.equals(onlineTarget)) {
            sender.sendMessage(Nachrichten.text(plugin.msg("bypass-block", Map.of("target", args[0]))));
            return true;
        }

        String rawScope = args[1];
        String scopeDisplay = MuteStore.normalizeScope(rawScope).equals("*") ? "überall" : rawScope;

        // Optional: Dauer ab args[2] erkennen
        long expiresAt = 0L;
        String durationDisplay = "permanent";
        String reason;
        if (args.length >= 3) {
            TimeParser.Result parsed = plugin.timeParser().parse(args[2]);
            if (parsed instanceof TimeParser.Result.Duration d) {
                expiresAt = System.currentTimeMillis() + d.millis();
                durationDisplay = DurationFormat.formatDuration(d.millis());
                reason = join(args, 3);
            } else if (parsed instanceof TimeParser.Result.Permanent) {
                reason = join(args, 3);
            } else {
                reason = join(args, 2);
            }
        } else {
            reason = "";
        }
        if (reason.isBlank()) {
            reason = plugin.defaultReason();
        }

        // Gruppenname validieren (außer everywhere)
        if (!MuteStore.isEverywhere(MuteStore.normalizeScope(rawScope))) {
            VoicechatServerApi api = plugin.voice().api();
            if (api == null) {
                sender.sendMessage(Nachrichten.text(plugin.msg("no-voicechat")));
                return true;
            }
            Group g = plugin.voice().findGroup(rawScope);
            if (g == null) {
                sender.sendMessage(Nachrichten.text(plugin.msg("no-group")));
                return true;
            }
            scopeDisplay = g.getName();
            rawScope = g.getName();
            if (!durationDisplay.equals("permanent")) {
                scopeDisplay = scopeDisplay + " (" + durationDisplay + ")";
            }
        } else if (!durationDisplay.equals("permanent")) {
            scopeDisplay = "überall (" + durationDisplay + ")";
        }

        // Bereits gemutet?
        MuteStore.MuteEntry existing = plugin.mutes().get(target.getUniqueId());
        if (existing != null && existing.scope().equalsIgnoreCase(MuteStore.normalizeScope(rawScope))) {
            sender.sendMessage(Nachrichten.text(plugin.msg("mute-active", Map.of("target", displayName(target)))));
            return true;
        }

        plugin.mutes().mute(target.getUniqueId(), rawScope, expiresAt, reason, sender.getName());
        sender.sendMessage(Nachrichten.text(plugin.msg("mute-ok", Map.of("target", displayName(target), "scope", scopeDisplay))));
        if (onlineTarget != null) {
            onlineTarget.sendMessage(Nachrichten.text(plugin.msg("mute-target", Map.of("scope", scopeDisplay, "reason", reason))));
        }
        return true;
    }

    private String displayName(OfflinePlayer p) {
        return p.getName() != null ? p.getName() : plugin.cachedName(p.getUniqueId());
    }

    private String join(String[] args, int from) {
        if (from >= args.length) {
            return "";
        }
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
            return VcExtensionPlugin.completePlayers(args[0]);
        }
        if (args.length == 2) {
            List<String> out = new ArrayList<>();
            String low = args[1].toLowerCase(Locale.ROOT);
            if ("everywhere".startsWith(low)) {
                out.add("everywhere");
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
        if (args.length == 3) {
            String low = args[2].toLowerCase(Locale.ROOT);
            List<String> cand = List.of("10m", "1h", "1d", "7d", "perm");
            List<String> out = new ArrayList<>();
            for (String c : cand) {
                if (c.startsWith(low)) {
                    out.add(c);
                }
            }
            return out;
        }
        return List.of();
    }
}
