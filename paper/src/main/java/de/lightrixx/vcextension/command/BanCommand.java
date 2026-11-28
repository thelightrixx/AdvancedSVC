package de.lightrixx.vcextension.command;

import de.lightrixx.vcextension.text.Nachrichten;
import de.lightrixx.vcextension.VcExtensionPlugin;
import de.lightrixx.vcextension.store.BanStore;
import de.lightrixx.vcextension.util.DurationFormat;
import de.lightrixx.vcextension.util.TimeParser;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;

/**
 * /vc-ban &lt;Spieler&gt; &lt;Dauer|perm&gt; [Grund].
 * Fehlt die Dauer oder ist sie ungültig, wird default-ban-duration aus der Config genutzt.
 * Blockiert Sprechen (Proximity + Gruppe) und Gruppenbeitritt bis zum Ablauf.
 */
public final class BanCommand implements CommandExecutor, TabCompleter {

    private final VcExtensionPlugin plugin;

    public BanCommand(VcExtensionPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length < 1) {
            sender.sendMessage(Nachrichten.text("<red>Benutzung: /vc-ban <Spieler> <Dauer|perm> [Grund]"));
            return true;
        }
        OfflinePlayer target = plugin.resolve(args[0]);
        if (target == null) {
            sender.sendMessage(Nachrichten.text("<red>Spieler '" + args[0] + "' wurde noch nie gesehen."));
            return true;
        }
        plugin.remember(target.getUniqueId(), target.getName() != null ? target.getName() : args[0]);
        String displayName = target.getName() != null ? target.getName() : plugin.cachedName(target.getUniqueId());

        Player onlineTarget = Bukkit.getPlayer(target.getUniqueId());
        if (onlineTarget != null && onlineTarget.hasPermission("vc-extension.bypass")
                && !sender.hasPermission("vc-extension.bypass") && !sender.equals(onlineTarget)) {
            sender.sendMessage(Nachrichten.text(plugin.msg("bypass-block", Map.of("target", displayName))));
            return true;
        }

        // Dauer + Grund auflösen
        long expiresAt;
        String durationDisplay;
        String reason;
        if (args.length >= 2) {
            TimeParser.Result parsed = plugin.timeParser().parse(args[1]);
            if (parsed instanceof TimeParser.Result.Duration d) {
                expiresAt = System.currentTimeMillis() + d.millis();
                durationDisplay = DurationFormat.formatDuration(d.millis());
                reason = join(args, 2);
                // Max-Dauer prüfen
                TimeParser.Result maxParsed = plugin.timeParser().parse(
                        plugin.getConfig().getString("max-ban-duration", "30d"));
                if (maxParsed instanceof TimeParser.Result.Duration max && d.millis() > max.millis()) {
                    sender.sendMessage(Nachrichten.text("<red>Maximale Ban-Dauer ist "
                            + DurationFormat.formatDuration(max.millis()) + "."));
                    return true;
                }
            } else if (parsed instanceof TimeParser.Result.Permanent) {
                expiresAt = 0L;
                durationDisplay = "permanent";
                reason = join(args, 2);
            } else {
                // args[1] ist kein gültiger Dauerwert → Default-Dauer + Grund ab args[1]
                TimeParser.Result def = plugin.timeParser().parse(
                        plugin.getConfig().getString("default-ban-duration", "1h"));
                if (def instanceof TimeParser.Result.Duration dd) {
                    expiresAt = System.currentTimeMillis() + dd.millis();
                    durationDisplay = DurationFormat.formatDuration(dd.millis());
                } else {
                    expiresAt = System.currentTimeMillis() + 3600_000L;
                    durationDisplay = "1h";
                }
                reason = join(args, 1);
            }
        } else {
            TimeParser.Result def = plugin.timeParser().parse(
                    plugin.getConfig().getString("default-ban-duration", "1h"));
            if (def instanceof TimeParser.Result.Duration dd) {
                expiresAt = System.currentTimeMillis() + dd.millis();
                durationDisplay = DurationFormat.formatDuration(dd.millis());
            } else {
                expiresAt = System.currentTimeMillis() + 3600_000L;
                durationDisplay = "1h";
            }
            reason = "";
        }
        if (reason.isBlank()) {
            reason = plugin.defaultReason();
        }

        BanStore.BanEntry existing = plugin.bans().get(target.getUniqueId());
        if (existing != null) {
            String until = existing.permanent() ? "permanent" : DurationFormat.formatUntil(existing.expiresAt());
            sender.sendMessage(Nachrichten.text(plugin.msg("ban-active", Map.of(
                    "target", displayName,
                    "until", until,
                    "reason", existing.reason().isEmpty() ? plugin.defaultReason() : existing.reason()))));
            return true;
        }

        plugin.bans().ban(target.getUniqueId(), expiresAt, reason, sender.getName());
        // Sofort aus der Gruppe werfen (wenn Voice bereit und verbunden)
        if (plugin.voice().api() != null) {
            plugin.voice().leaveGroup(target.getUniqueId());
        }
        sender.sendMessage(Nachrichten.text(plugin.msg("ban-ok", Map.of("target", displayName, "duration", durationDisplay))));
        if (onlineTarget != null) {
            onlineTarget.sendMessage(Nachrichten.text(plugin.msg("ban-target", Map.of("duration", durationDisplay, "reason", reason))));
        }
        return true;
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
            String low = args[1].toLowerCase();
            List<String> out = new java.util.ArrayList<>();
            for (String c : List.of("10m", "1h", "1d", "7d", "30d", "perm")) {
                if (c.startsWith(low)) {
                    out.add(c);
                }
            }
            return out;
        }
        return List.of();
    }
}
