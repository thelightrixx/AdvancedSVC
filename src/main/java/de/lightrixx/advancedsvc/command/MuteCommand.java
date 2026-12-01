package de.lightrixx.advancedsvc.command;

import de.lightrixx.advancedsvc.text.Nachrichten;
import de.lightrixx.advancedsvc.AdvancedSVCPlugin;
import de.lightrixx.advancedsvc.store.MuteStore;
import de.lightrixx.advancedsvc.util.DurationFormat;
import de.lightrixx.advancedsvc.util.TimeParser;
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
 * /advancedsvc mute &lt;Spieler&gt; &lt;Gruppenname|everywhere&gt; [Dauer] [Grund]
 * Ohne Dauer = permanent bis /advancedsvc unmute. Dauer-Formate: 30s, 10m, 2h, 7d, 1w, 1mo, 1y, perm.
 */
public final class MuteCommand implements CommandExecutor, TabCompleter {

    private final AdvancedSVCPlugin plugin;

    public MuteCommand(AdvancedSVCPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(Nachrichten.text("<red>Verwendung: /advancedsvc mute <Spieler> <Gruppenname|everywhere> [Dauer] [Grund]"));
            return true;
        }
        OfflinePlayer target = plugin.resolve(args[0]);
        if (target == null) {
            sender.sendMessage(Nachrichten.text("<red>Spieler '{name}' ist auf diesem Server nicht bekannt.", Map.of("name", args[0])));
            return true;
        }
        plugin.remember(target.getUniqueId(), target.getName() != null ? target.getName() : args[0]);

        // Bypass-Schutz
        Player onlineTarget = Bukkit.getPlayer(target.getUniqueId());
        if (onlineTarget != null && onlineTarget.hasPermission("advancedsvc.bypass")
                && !sender.hasPermission("advancedsvc.bypass") && !sender.equals(onlineTarget)) {
            sender.sendMessage(Nachrichten.text(plugin.msg("bypass-block", Map.of("target", args[0]))));
            return true;
        }

        de.lightrixx.advancedsvc.util.GruppenArgument gruppe;
        try { gruppe = de.lightrixx.advancedsvc.util.GruppenArgument.lesen(args, 1); }
        catch (IllegalArgumentException failure) { sender.sendMessage(plugin.msg("group-syntax")); return true; }
        String rawScope = gruppe.name();
        String scopeDisplay = MuteStore.normalizeScope(rawScope).equals("*") ? "überall" : rawScope;

        // Optional: Dauer ab args[2] erkennen
        long expiresAt = 0L;
        String durationDisplay = "permanent";
        String reason;
        int optional = gruppe.danach();
        if (args.length > optional) {
            TimeParser.Result parsed = plugin.timeParser().parse(args[optional]);
            if (parsed instanceof TimeParser.Result.Duration d) {
                try {
                    expiresAt = TimeParser.expiresAt(System.currentTimeMillis(), d.millis());
                } catch (ArithmeticException failure) {
                    sender.sendMessage(Nachrichten.text("<red>Diese Dauer ist zu groß."));
                    return true;
                }
                durationDisplay = DurationFormat.formatDuration(d.millis());
                reason = join(args, optional + 1);
            } else if (parsed instanceof TimeParser.Result.Permanent) {
                reason = join(args, optional + 1);
            } else {
                if (args[optional].matches("[+\\-]?[0-9].*")) {
                    sender.sendMessage(Nachrichten.text("<red>Ungültige Dauer. Beispiel: 30m, 1h30m oder perm."));
                    return true;
                }
                reason = join(args, optional);
            }
        } else {
            reason = "";
        }
        try { reason = plugin.grund(reason); }
        catch (IllegalArgumentException failure) { sender.sendMessage(plugin.msg("reason-invalid")); return true; }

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

        String scope = rawScope, display = scopeDisplay, grund = reason, actor = sender.getName(); long end = expiresAt;
        plugin.speichern(sender, () -> { plugin.mutes().mute(target.getUniqueId(), scope, end, grund, actor, existing); return true; }, ok -> {
            sender.sendMessage(plugin.msg("mute-ok", Map.of("target", displayName(target), "scope", display)));
            if (onlineTarget != null && onlineTarget.isOnline()) onlineTarget.sendMessage(plugin.msg("mute-target", Map.of("scope", display, "reason", grund)));
        });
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
            return AdvancedSVCPlugin.completePlayers(args[0]);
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
                        out.add(de.lightrixx.advancedsvc.util.GruppenArgument.vervollstaendigen(g.getName()));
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
