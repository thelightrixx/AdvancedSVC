package de.lightrixx.advancedsvc.command;

import de.lightrixx.advancedsvc.AdvancedSVCPlugin;
import de.lightrixx.advancedsvc.store.BanStore;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class VerwaltungCommandTest {
    @Test void fachbefehleUnterDemHauptbefehlNutzenDieselbenSpeicherauftraege() {
        var plugin = mock(AdvancedSVCPlugin.class);
        var sender = mock(CommandSender.class);
        when(sender.hasPermission("advancedsvc.unban")).thenReturn(true);
        var target = mock(OfflinePlayer.class);
        when(target.getUniqueId()).thenReturn(UUID.randomUUID());
        when(target.getName()).thenReturn("Alex");
        when(plugin.resolve("Alex")).thenReturn(target);
        when(plugin.bans()).thenReturn(mock(BanStore.class));
        var root = mock(Command.class); when(root.getName()).thenReturn("advancedsvc");
        var backend = new VerwaltungCommand(plugin);
        var familie = FamilienBefehle.verbinden(backend, backend, (ziel, key, werte) -> { });
        familie.onCommand(sender, root, "asvc", new String[]{"UNBAN", "Alex"});
        verify(plugin).speichern(eq(sender), any(), any());
        familie.onCommand(sender, root, "asvc", new String[]{"unban", "Alex", "zu-viel"});
        verify(plugin, times(1)).speichern(eq(sender), any(), any());
    }

    @Test void hilfeUndTabVerbergenFremdeVerwaltungsrechte() {
        var plugin = mock(AdvancedSVCPlugin.class);
        var sender = mock(CommandSender.class);
        when(sender.hasPermission("advancedsvc.help")).thenReturn(true);
        when(sender.hasPermission("advancedsvc.version")).thenReturn(true);
        var backend = new VerwaltungCommand(plugin);
        var root = mock(Command.class); when(root.getName()).thenReturn("advancedsvc");
        assertEquals(List.of("help", "version"), backend.onTabComplete(sender, root, "asvc", new String[]{""}));
        assertTrue(backend.onTabComplete(sender, root, "asvc", new String[]{"history", ""}).isEmpty());
        verifyNoInteractions(plugin);
    }
}
