package de.lightrixx.advancedsvc.command;

import de.lightrixx.advancedsvc.text.Nachrichten;
import de.lightrixx.advancedsvc.AdvancedSVCPlugin;
import de.lightrixx.advancedsvc.store.BanStore;
import de.lightrixx.advancedsvc.store.MuteStore;
import de.lightrixx.advancedsvc.util.DurationFormat;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;

/** /advancedsvc status [Spieler] – Gruppe, Verbindung, Mute und Ban anzeigen. */
public final class StatusCommand implements CommandExecutor, TabCompleter {

    private final AdvancedSVCPlugin plugin;

    public StatusCommand(AdvancedSVCPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        OfflinePlayer target;
        if (args.length == 0) {
            if (!(sender instanceof Player p)) {
                sender.sendMessage(Nachrichten.text("<red>Verwendung: /advancedsvc status <Spieler>"));
                return true;
            }
            target = p;
        } else {
            target = plugin.resolve(args[0]);
            if (target == null) {
                sender.sendMessage(Nachrichten.text("<red>Spieler '{name}' ist auf diesem Server nicht bekannt.", Map.of("name", args[0])));
                return true;
            }
        }
        String name = target.getName() != null ? target.getName() : plugin.cachedName(target.getUniqueId());
        sender.sendMessage(Nachrichten.text("<aqua>Voice-Status von <yellow>{name}", Map.of("name", name)));

        if (plugin.voice().api() == null) {
            sender.sendMessage(Nachrichten.text("<gray>VoiceChat: <red> nicht bereit"));
        } else {
            var con = plugin.voice().api().getConnectionOf(target.getUniqueId());
            if (con == null) {
                sender.sendMessage(Nachrichten.text("<gray>VoiceChat: <red> nicht verbunden (Mod fehlt / offline)"));
            } else {
                String group = plugin.voice().currentGroupName(target.getUniqueId());
                sender.sendMessage(Nachrichten.text("<gray>Gruppe: <yellow>{group}", Map.of("group", group == null ? "keine (Umgebungschat)" : group)));
            }
        }

        MuteStore.MuteEntry mute = plugin.mutes().get(target.getUniqueId());
        if (mute == null) {
            sender.sendMessage(Nachrichten.text("<gray>Mute: <green> nein"));
        } else {
            String until = mute.expiresAt() <= 0 ? "permanent"
                    : DurationFormat.formatUntil(mute.expiresAt());
            String scope = mute.scope().equals("*") ? "überall" : mute.scope();
            String reason = mute.reason().isEmpty() ? plugin.defaultReason() : mute.reason();
            sender.sendMessage(Nachrichten.text("<gray>Mute: <red>ja <gray>({scope}, bis {until})", Map.of("scope", scope, "until", until)));
            sender.sendMessage(Nachrichten.text("<gray>Grund: <white>{reason}", Map.of("reason", reason)));
        }

        BanStore.BanEntry ban = plugin.bans().get(target.getUniqueId());
        if (ban == null) {
            sender.sendMessage(Nachrichten.text("<gray>Ban: <green> nein"));
        } else {
            String until = ban.permanent() ? "permanent" : DurationFormat.formatUntil(ban.expiresAt());
            String reason = ban.reason().isEmpty() ? plugin.defaultReason() : ban.reason();
            sender.sendMessage(Nachrichten.text("<gray>Ban: <red> ja <dark_gray>(<gray>bis " + until + "<dark_gray>)"));
            sender.sendMessage(Nachrichten.text("<gray>Grund: <white>{reason}", Map.of("reason", reason)));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return AdvancedSVCPlugin.completePlayers(args[0]);
        }
        return List.of();
    }
}
