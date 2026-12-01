package de.lightrixx.advancedsvc;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import de.lightrixx.advancedsvc.store.BanStore;
import de.lightrixx.advancedsvc.store.MuteStore;
import org.slf4j.LoggerFactory;
import java.util.UUID;

class AdvancedSVCEinstellungenTest {
    @Test
    void lehntDefektesYamlFalscheTypenUndUngueltigeDauernAb(@TempDir Path directory) throws Exception {
        var file = directory.resolve("config.yml");
        for (String invalid : new String[]{"prefix: [", "prefix: true", "default-ban-duration: 20", "max-ban-duration: 0s", "max-ban-duration: morgen"}) {
            Files.writeString(file, invalid);
            assertThrows(IllegalStateException.class, () -> AdvancedSVCEinstellungen.laden(file.toFile(), getClass().getResourceAsStream("/config.yml")), invalid);
            assertEquals(invalid, Files.readString(file));
        }
    }

    @Test
    void erhaeltAlteFarbcodesUndErgaenztFehlendeWerteNurImSpeicher(@TempDir Path directory) throws Exception {
        var file = directory.resolve("config.yml");
        String original = "prefix: '§aEigener Server'\n";
        Files.writeString(file, original);
        var settings = AdvancedSVCEinstellungen.laden(file.toFile(), getClass().getResourceAsStream("/config.yml"));
        assertEquals("§aEigener Server", settings.getString("prefix"));
        assertEquals("1h", settings.getString("default-ban-duration"));
        assertEquals(original, Files.readString(file));
    }

    @Test
    void fehlerInDerLetztenDateiVerhindertEineHalbeUebernahme(@TempDir Path directory) throws Exception {
        AdvancedSVCPlugin plugin = mock(AdvancedSVCPlugin.class);
        when(plugin.getDataFolder()).thenReturn(directory.toFile());
        when(plugin.getResource("config.yml")).thenAnswer(call -> getClass().getResourceAsStream("/config.yml"));
        when(plugin.getSLF4JLogger()).thenReturn(LoggerFactory.getLogger(AdvancedSVCEinstellungenTest.class));
        doCallRealMethod().when(plugin).reloadSettings();
        doCallRealMethod().when(plugin).reloadAll();
        doCallRealMethod().when(plugin).settings();
        Files.writeString(directory.resolve("config.yml"), "prefix: Alt\n");
        plugin.reloadSettings();
        var mutes = new MuteStore(plugin);
        var bans = new BanStore(plugin);
        var old = UUID.randomUUID();
        var next = UUID.randomUUID();
        mutes.mute(old, "everywhere", 0, "Alt", "Team");
        bans.ban(old, 0, "Alt", "Team");
        for (String name : new String[]{"muteStore", "banStore"}) {
            var field = AdvancedSVCPlugin.class.getDeclaredField(name);
            field.setAccessible(true);
            field.set(plugin, name.equals("muteStore") ? mutes : bans);
        }
        String oldBans = Files.readString(directory.resolve("bans.yml"));
        Files.writeString(directory.resolve("config.yml"), "prefix: Neu\n");
        Files.writeString(directory.resolve("mutes.yml"), next + ":\n  scope: '*'\n  expiresAt: 0\n");
        Files.writeString(directory.resolve("bans.yml"), "keine-uuid: {}\n");
        assertThrows(IllegalStateException.class, plugin::reloadAll);
        assertEquals("Alt", plugin.settings().getString("prefix"));
        assertNotNull(mutes.get(old));
        assertNull(mutes.get(next));
        assertNotNull(bans.get(old));
        Files.writeString(directory.resolve("bans.yml"), oldBans);
        plugin.reloadAll();
        assertEquals("Neu", plugin.settings().getString("prefix"));
        assertNull(mutes.get(old));
        assertNotNull(mutes.get(next));
    }
}
