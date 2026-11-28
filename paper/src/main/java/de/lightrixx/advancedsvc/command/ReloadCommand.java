package de.lightrixx.advancedsvc.command;

import de.lightrixx.advancedsvc.text.Nachrichten;
import de.lightrixx.advancedsvc.AdvancedSVCPlugin;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.List;

/** /advancedsvc reload lädt Einstellungen, Mutes und Bans nach vollständiger Leseprüfung. */
public final class ReloadCommand implements CommandExecutor, TabCompleter {

    private final AdvancedSVCPlugin plugin;

    public ReloadCommand(AdvancedSVCPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length != 0) { sender.sendMessage(plugin.msg("help")); return true; }
        plugin.speichern(sender, () -> { plugin.reloadAll(); return true; }, ok -> sender.sendMessage(plugin.msg("reload-ok")));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return List.of();
    }
}
