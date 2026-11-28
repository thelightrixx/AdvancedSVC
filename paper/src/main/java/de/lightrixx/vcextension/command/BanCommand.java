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
 * Ohne Dauer gilt default-ban-duration. Ein Grund darf direkt nach dem Namen folgen.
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
            sender.sendMessage(Nachrichten.text("<red>Spieler '{name}' ist auf diesem Server nicht bekannt.", Map.of("name", args[0])));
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
            if (!sender.hasPermission("vc-extension.ban.perm")) {
                sender.sendMessage(Nachrichten.text("<red>Für dauerhafte Voice-Bans fehlt dir vc-extension.ban.perm."));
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

        try {
            plugin.bans().ban(target.getUniqueId(), expiresAt, reason, sender.getName());
        } catch (IllegalStateException failure) {
            sender.sendMessage(Nachrichten.text("<red>Die Änderung konnte nicht gespeichert werden. Der bisherige Stand gilt weiter; Details stehen im Serverlog."));
            return true;
        }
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
