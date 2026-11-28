package de.lightrixx.advancedsvc.command;

import de.lightrixx.advancedsvc.AdvancedSVCPlugin;
import de.lightrixx.advancedsvc.store.StrafVerlauf;
import de.lightrixx.advancedsvc.util.DurationFormat;
import org.bukkit.command.*;
import java.util.*;

public final class VerwaltungCommand implements CommandExecutor, TabCompleter {
    private final AdvancedSVCPlugin plugin;
    private final Map<String, CommandExecutor> fachlich;
    public VerwaltungCommand(AdvancedSVCPlugin plugin) {
        this.plugin = plugin;
        fachlich = Map.of("adminjoin", new AdminjoinCommand(plugin), "mute", new MuteCommand(plugin),
                "unmute", new UnmuteCommand(plugin), "kick", new KickCommand(plugin),
                "ban", new BanCommand(plugin), "unban", new UnbanCommand(plugin),
                "list", new ListCommand(plugin), "status", new StatusCommand(plugin));
    }
    private record Zeile(UUID spieler, String art, String bereich, long ende, String grund, String von) {}
    private record Ereignis(String art, StrafVerlauf wert) {}

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String name = command.getName();
        if (name.equals("advancedsvc")) {
            String action = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
            if (action.equals("help")) { sender.sendMessage(plugin.msg("help")); return true; }
            String right = "advancedsvc." + action;
            if (!sender.hasPermission(right)) { sender.sendMessage(plugin.msg("no-permission")); return true; }
            String[] rest = Arrays.copyOfRange(args, 1, args.length);
            if (fachlich.containsKey(action)) return fachlich.get(action).onCommand(sender, command, label, rest);
            if (action.equals("punishments") || action.equals("history")) {
                try {
                    if (action.equals("history")) history(sender, rest); else active(sender, rest);
                } catch (IllegalArgumentException failure) { sender.sendMessage(plugin.msg("list-syntax")); }
                return true;
            }
            if (args.length != 1) { sender.sendMessage(plugin.msg("help")); return true; }
            switch (action) {
                case "version" -> sender.sendMessage(plugin.msg("version", Map.of("version", plugin.getPluginMeta().getVersion())));
                case "diagnostics" -> sender.sendMessage(plugin.msg("diagnostics", Map.of("mutes", String.valueOf(plugin.mutes().snapshot().size()), "bans", String.valueOf(plugin.bans().snapshot().size()), "history", String.valueOf(plugin.mutes().history().size() + plugin.bans().history().size()), "voice", plugin.voice().api() == null ? "wartet auf Voice Chat" : "bereit")));
                case "reload" -> new ReloadCommand(plugin).onCommand(sender, command, label, new String[0]);
                default -> sender.sendMessage(plugin.msg("help"));
            }
            return true;
        }
        if (!sender.hasPermission(name.equals("asvc-history") ? "advancedsvc.history" : "advancedsvc.punishments")) { sender.sendMessage(plugin.msg("no-permission")); return true; }
        try {
            if (name.equals("asvc-history")) history(sender, args); else active(sender, args);
        } catch (IllegalArgumentException failure) { sender.sendMessage(plugin.msg("list-syntax")); }
        return true;
    }
    private void active(CommandSender sender, String[] args) {
        if (args.length > 2) throw new IllegalArgumentException("Syntax");
        String kind = args.length == 0 ? "all" : args[0].toLowerCase(Locale.ROOT);
        if (!List.of("all", "mute", "ban").contains(kind)) throw new IllegalArgumentException("Art");
        int page = args.length == 2 ? Integer.parseInt(args[1]) : 1;
        var lines = new ArrayList<Zeile>();
        if (!kind.equals("ban")) plugin.mutes().snapshot().forEach((id, e) -> lines.add(new Zeile(id, "Mute", e.scope(), e.expiresAt(), e.reason(), e.by())));
        if (!kind.equals("mute")) plugin.bans().snapshot().forEach((id, e) -> lines.add(new Zeile(id, "Ban", "*", e.expiresAt(), e.reason(), e.by())));
        lines.sort(Comparator.comparing((Zeile row) -> plugin.cachedName(row.spieler()), String.CASE_INSENSITIVE_ORDER).thenComparing(Zeile::art).thenComparing(Zeile::spieler));
        var selected = seite(lines, page);
        sender.sendMessage(plugin.msg("punishments-title", Map.of("count", String.valueOf(lines.size()), "page", String.valueOf(page), "pages", String.valueOf(Math.max(1, (lines.size() + 9) / 10)))));
        for (var row : selected) sender.sendMessage(plugin.msg("punishment-row", Map.of("player", plugin.cachedName(row.spieler()), "uuid", row.spieler().toString(), "kind", row.art(), "scope", row.bereich().equals("*") ? "überall" : row.bereich(), "until", ende(row.ende()), "reason", row.grund(), "by", row.von())));
    }
    private void history(CommandSender sender, String[] args) {
        if (args.length < 1 || args.length > 2) throw new IllegalArgumentException("Syntax");
        UUID id;
        try { id = UUID.fromString(args[0]); }
        catch (IllegalArgumentException failure) {
            var target = plugin.resolve(args[0]);
            if (target == null) { sender.sendMessage(plugin.msg("unknown-player", Map.of("player", args[0]))); return; }
            id = target.getUniqueId();
        }
        UUID selected = id;
        var rows = new ArrayList<Ereignis>();
        plugin.mutes().history().stream().filter(e -> e.spieler().equals(selected)).forEach(e -> rows.add(new Ereignis("Mute", e)));
        plugin.bans().history().stream().filter(e -> e.spieler().equals(selected)).forEach(e -> rows.add(new Ereignis("Ban", e)));
        rows.sort(Comparator.comparingLong((Ereignis e) -> e.wert().zeit()).reversed().thenComparing(e -> e.wert().id()));
        int page = args.length == 2 ? Integer.parseInt(args[1]) : 1;
        var pageRows = seite(rows, page);
        sender.sendMessage(plugin.msg("history-title", Map.of("player", plugin.cachedName(id), "count", String.valueOf(rows.size()), "page", String.valueOf(page), "pages", String.valueOf(Math.max(1, (rows.size() + 9) / 10)))));
        for (var row : pageRows) {
            var e = row.wert();
            sender.sendMessage(plugin.msg("history-row", Map.of("kind", row.art(), "action", switch (e.aktion()) { case "SET" -> "gesetzt/ersetzt"; case "REMOVE" -> "aufgehoben"; default -> "abgelaufen"; }, "time", DurationFormat.formatUntil(e.zeit()), "scope", e.bereich().equals("*") ? "überall" : e.bereich(), "until", ende(e.ende()), "reason", e.grund(), "by", e.von())));
        }
    }
    private static String ende(long time) { return time == 0 ? "permanent" : DurationFormat.formatUntil(time); }
    private static <T> List<T> seite(List<T> rows, int page) {
        int pages = Math.max(1, (rows.size() + 9) / 10);
        if (page < 1 || page > pages) throw new IllegalArgumentException("Seite");
        return rows.subList((page - 1) * 10, Math.min(page * 10, rows.size()));
    }
    @Override public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equals("advancedsvc")) {
            if (args.length == 1) return BefehlsKatalog.EINTRAEGE.stream()
                    .filter(e -> e.sichtbar(sender, CommandSender::hasPermission)).map(FamilienBefehle.Eintrag::name)
                    .filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
            if (args.length < 2) return List.of();
            String action = args[0].toLowerCase(Locale.ROOT);
            if (!sender.hasPermission("advancedsvc." + action)) return List.of();
            if (fachlich.get(action) instanceof TabCompleter completer)
                return completer.onTabComplete(sender, command, alias, Arrays.copyOfRange(args, 1, args.length));
            if (action.equals("punishments") && args.length == 2) return List.of("all", "mute", "ban").stream()
                    .filter(s -> s.startsWith(args[1].toLowerCase(Locale.ROOT))).toList();
            if (action.equals("history") && args.length == 2) return AdvancedSVCPlugin.completePlayers(args[1]);
            return List.of();
        }
        if (command.getName().equals("asvc-punishments") && sender.hasPermission("advancedsvc.punishments") && args.length == 1) return List.of("all", "mute", "ban").stream().filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        if (command.getName().equals("asvc-history") && sender.hasPermission("advancedsvc.history") && args.length == 1) return AdvancedSVCPlugin.completePlayers(args[0]);
        return List.of();
    }
}
