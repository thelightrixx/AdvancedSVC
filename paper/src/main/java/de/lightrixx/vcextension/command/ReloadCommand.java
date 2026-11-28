package de.lightrixx.vcextension.command;

import de.lightrixx.vcextension.text.Nachrichten;
import de.lightrixx.vcextension.VcExtensionPlugin;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.List;

/** /vc-reload lädt Einstellungen, Mutes und Bans nach vollständiger Leseprüfung. */
public final class ReloadCommand implements CommandExecutor, TabCompleter {

    private final VcExtensionPlugin plugin;

    public ReloadCommand(VcExtensionPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        try {
            plugin.reloadAll();
        } catch (IllegalStateException failure) {
            plugin.getSLF4JLogger().warn("VcExtension konnte die Dateien nicht neu laden.", failure);
            sender.sendMessage(Nachrichten.text("<red>Die Dateien konnten nicht geladen werden. Der bisherige Stand gilt weiter; Details stehen im Serverlog."));
            return true;
        }
        sender.sendMessage(Nachrichten.text("<green>VcExtension neu geladen."));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return List.of();
    }
}
