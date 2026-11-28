package de.lightrixx.advancedsvc.command;

import de.lightrixx.advancedsvc.text.Nachrichten;
import de.lightrixx.advancedsvc.AdvancedSVCPlugin;
import de.lightrixx.advancedsvc.store.BanStore;
import de.lightrixx.advancedsvc.util.DurationFormat;
import de.lightrixx.advancedsvc.util.TimeParser;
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
 * /advancedsvc ban &lt;Spieler&gt; &lt;Dauer|perm&gt; [Grund].
 * Ohne Dauer gilt default-ban-duration. Ein Grund darf direkt nach dem Namen folgen.
 * Blockiert Sprechen (Proximity + Gruppe) und Gruppenbeitritt bis zum Ablauf.
 */
public final class BanCommand implements CommandExecutor, TabCompleter {

    private final AdvancedSVCPlugin plugin;

    public BanCommand(AdvancedSVCPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length < 1) {
            sender.sendMessage(Nachrichten.text("<red>Verwendung: /advancedsvc ban <Spieler> <Dauer|perm> [Grund]"));
            return true;
        }
        OfflinePlayer target = plugin.resolve(args[0]);
        if (target == null) {
            sender.sendMessage(Nachrichten.text("<red>Spieler '{name}' ist auf diesem Server nicht bekannt.", Map.of("name", args[0])));
            return true;
        }
        plugin.remember(target.getUniqueId(), target.getName() != null ? target.getName() : args[0]);
        String displayName = target.getName() != null ? target.getName() : plugin.cachedName(target.getUniqueId());

        Player onlineTarget = Bukkit.getPlayer(target.getUniqueId());
        if (onlineTarget != null && onlineTarget.hasPermission("advancedsvc.bypass")
                && !sender.hasPermission("advancedsvc.bypass") && !sender.equals(onlineTarget)) {
            sender.sendMessage(Nachrichten.text(plugin.msg("bypass-block", Map.of("target", displayName))));
            return true;
        }

        int reasonStart = 1;
        TimeParser.Result parsed = plugin.timeParser().parse(
                plugin.settings().getString("default-ban-duration", "1h"));
        if (args.length >= 2) {
            TimeParser.Result explicit = plugin.timeParser().parse(args[1]);
            if (!(explicit instanceof TimeParser.Result.Invalid)) {
                parsed = explicit;
                reasonStart = 2;
            } else if (args[1].matches("[+\\-]?[0-9].*")) {
                sender.sendMessage(Nachrichten.text("<red>Ungültige Dauer. Beispiel: 30m, 1h30m oder perm."));
                return true;
            }
        }
        if (parsed instanceof TimeParser.Result.Invalid) {
            sender.sendMessage(Nachrichten.text("<red>default-ban-duration in config.yml ist ungültig."));
            return true;
        }
        long expiresAt;
        String durationDisplay;
        if (parsed instanceof TimeParser.Result.Permanent) {
            if (!sender.hasPermission("advancedsvc.ban.perm")) {
                sender.sendMessage(Nachrichten.text("<red>Für dauerhafte Voice-Bans fehlt dir advancedsvc.ban.perm."));
                return true;
            }
            expiresAt = 0L;
            durationDisplay = "permanent";
        } else {
            long duration = ((TimeParser.Result.Duration) parsed).millis();
            TimeParser.Result maximum = plugin.timeParser().parse(
                    plugin.settings().getString("max-ban-duration", "30d"));
            if (maximum instanceof TimeParser.Result.Invalid) {
                sender.sendMessage(Nachrichten.text("<red>max-ban-duration in config.yml ist ungültig."));
                return true;
            }
            if (maximum instanceof TimeParser.Result.Duration max && duration > max.millis()) {
                sender.sendMessage(Nachrichten.text("<red>Ein Voice-Ban darf höchstens {duration} dauern.",
                        Map.of("duration", DurationFormat.formatDuration(max.millis()))));
                return true;
            }
            try {
                expiresAt = TimeParser.expiresAt(System.currentTimeMillis(), duration);
            } catch (ArithmeticException failure) {
                sender.sendMessage(Nachrichten.text("<red>Diese Dauer ist zu groß."));
                return true;
            }
            durationDisplay = DurationFormat.formatDuration(duration);
        }
        String reason = join(args, reasonStart);
        try { reason = plugin.grund(reason); }
        catch (IllegalArgumentException failure) { sender.sendMessage(plugin.msg("reason-invalid")); return true; }

        BanStore.BanEntry existing = plugin.bans().get(target.getUniqueId());
        if (existing != null) {
            String until = existing.permanent() ? "permanent" : DurationFormat.formatUntil(existing.expiresAt());
            sender.sendMessage(Nachrichten.text(plugin.msg("ban-active", Map.of(
                    "target", displayName,
                    "until", until,
                    "reason", existing.reason().isEmpty() ? plugin.defaultReason() : existing.reason()))));
            return true;
        }

        String grund = reason, actor = sender.getName();
        plugin.speichern(sender, () -> { plugin.bans().banIfAbsent(target.getUniqueId(), expiresAt, grund, actor); return true; }, ok -> {
            if (plugin.voice().api() != null) plugin.voice().leaveGroup(target.getUniqueId());
            sender.sendMessage(plugin.msg("ban-ok", Map.of("target", displayName, "duration", durationDisplay)));
            if (onlineTarget != null && onlineTarget.isOnline()) onlineTarget.sendMessage(plugin.msg("ban-target", Map.of("duration", durationDisplay, "reason", grund)));
        });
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
            return AdvancedSVCPlugin.completePlayers(args[0]);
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
