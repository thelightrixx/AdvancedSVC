package de.lightrixx.vcextension.store;

import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class VoiceStrafenTest {
    @TempDir Path directory;
    private BanStore bans;
    private MuteStore mutes;
    private final UUID player = UUID.randomUUID();

    @BeforeEach
    void stores() {
        JavaPlugin plugin = mock(JavaPlugin.class);
        when(plugin.getDataFolder()).thenReturn(directory.toFile());
        when(plugin.getSLF4JLogger()).thenReturn(LoggerFactory.getLogger(VoiceStrafenTest.class));
        bans = new BanStore(plugin);
        mutes = new MuteStore(plugin);
        bans.load();
        mutes.load();
    }

    private void blockBackup(String name) throws Exception {
        Path backup = directory.resolve(name + ".bak");
        Files.deleteIfExists(backup);
        Files.createDirectory(backup);
        Files.writeString(backup.resolve("block"), "Simulierter Schreibfehler");
    }

    @Test
    void fehlgeschlageneBansUndAufhebungenAendernDenAktivenStandNicht() throws Exception {
        bans.ban(player, 0, "Ursprünglicher Grund", "Team");
        String original = Files.readString(directory.resolve("bans.yml"));
        blockBackup("bans.yml");
        UUID other = UUID.randomUUID();
        assertThrows(IllegalStateException.class, () -> bans.ban(other, 0, "Neu", "Team"));
        assertNull(bans.get(other));
        assertThrows(IllegalStateException.class, () -> bans.ban(player, 0, "Ersetzt", "Team"));
        assertEquals("Ursprünglicher Grund", bans.get(player).reason());
        assertThrows(IllegalStateException.class, () -> bans.unban(player));
        assertNotNull(bans.get(player));
        assertEquals(original, Files.readString(directory.resolve("bans.yml")));
    }

    @Test
    void fehlgeschlageneMutesUndAufhebungenAendernDenAktivenStandNicht() throws Exception {
        mutes.mute(player, "Lobby", 0, "Ursprünglicher Grund", "Team");
        String original = Files.readString(directory.resolve("mutes.yml"));
        blockBackup("mutes.yml");
        assertThrows(IllegalStateException.class, () -> mutes.mute(player, "everywhere", 0, "Ersetzt", "Team"));
        assertEquals("lobby", mutes.get(player).scope());
        assertThrows(IllegalStateException.class, () -> mutes.unmuteAll(player));
        assertThrows(IllegalStateException.class, () -> mutes.unmute(player, "Lobby"));
        assertThrows(IllegalStateException.class, () -> mutes.unmute(player, "all"));
        assertNotNull(mutes.get(player));
        assertEquals(original, Files.readString(directory.resolve("mutes.yml")));
    }

    @Test
    void fehlerBeimLadenErhaltenDateiUndBisherigenStand() throws Exception {
        bans.ban(player, 0, "Vorhanden", "Team");
        mutes.mute(player, "everywhere", 0, "Vorhanden", "Team");
        for (String invalid : new String[]{"kein-uuid: {}\n", player + ":\n  expiresAt: morgen\n", player + ": kein-objekt\n"}) {
            Files.writeString(directory.resolve("bans.yml"), invalid);
            Files.writeString(directory.resolve("mutes.yml"), invalid);
            assertThrows(IllegalStateException.class, bans::load);
            assertThrows(IllegalStateException.class, mutes::load);
            assertEquals("Vorhanden", bans.get(player).reason());
            assertEquals("Vorhanden", mutes.get(player).reason());
            assertEquals(invalid, Files.readString(directory.resolve("bans.yml")));
            assertEquals(invalid, Files.readString(directory.resolve("mutes.yml")));
        }
    }

    @Test
    void ablaufpruefungenUndStatusSchreibenKeineDateien() throws Exception {
        bans.ban(player, 1, "Abgelaufen", "Team");
        mutes.mute(player, "everywhere", 1, "Abgelaufen", "Team");
        String original = Files.readString(directory.resolve("bans.yml"));
        blockBackup("bans.yml");
        blockBackup("mutes.yml");
        assertNull(bans.get(player));
        assertNull(mutes.get(player));
        assertTrue(bans.snapshot().isEmpty());
        assertTrue(mutes.snapshot().isEmpty());
        assertEquals(original, Files.readString(directory.resolve("bans.yml")));
        assertThrows(IllegalStateException.class, bans::purgeExpired);
        assertThrows(IllegalStateException.class, mutes::purgeExpired);
        assertNull(bans.get(player));
        assertNull(mutes.get(player));
    }

    @Test
    void paralleleAenderungenGehenNichtVerlorenUndBleibenNachNeuladenErhalten() throws Exception {
        var players = IntStream.range(0, 12).mapToObj(i -> UUID.randomUUID()).toList();
        try (var executor = Executors.newFixedThreadPool(3)) {
            var tasks = players.stream().map(id -> executor.submit(() -> {
                bans.ban(id, 0, "Test", "Team");
                mutes.mute(id, "everywhere", 0, "Test", "Team");
            })).toList();
            for (var task : tasks) task.get();
        }
        bans.load();
        mutes.load();
        assertEquals(players.size(), bans.snapshot().size());
        assertEquals(players.size(), mutes.snapshot().size());
        assertTrue(mutes.unmuteAll(players.getFirst()));
        mutes.load();
        assertEquals(players.size() - 1, mutes.snapshot().size());
    }

    @Test void verlaufWirdGemeinsamMitDerStrafeGespeichertUndUeberlebtAufhebungUndNeustart() throws Exception {
        mutes.mute(player, "Raid Team", 0, "Spam", "Team");
        mutes.mute(player, "everywhere", 0, "Wiederholt", "Admin");
        assertTrue(mutes.unmuteAll(player, "Moderator"));
        mutes.load();
        assertNull(mutes.get(player)); assertEquals(3, mutes.history().size());
        assertEquals("REMOVE", mutes.history().getLast().aktion());
        assertEquals("Moderator", mutes.history().getLast().von());
        bans.ban(player, 1, "Alt", "Team"); bans.purgeExpired(); bans.load();
        assertEquals("EXPIRE", bans.history().getLast().aktion());
        blockBackup("mutes.yml");
        assertThrows(IllegalStateException.class, () -> mutes.mute(player, "everywhere", 0, "Neu", "Team"));
        assertEquals(3, mutes.history().size());
        assertThrows(UnsupportedOperationException.class, () -> mutes.history().clear());
    }

    @Test void ungueltigerVerlaufUndDoppelteSchluesselVerwerfenDenGesamtenLadevorgang() throws Exception {
        bans.ban(player, 0, "Bestehend", "Team");
        String old = Files.readString(directory.resolve("bans.yml"));
        Files.writeString(directory.resolve("bans.yml"), old.replace("_history:", "_history: ungueltig\nsonstiges:"));
        assertThrows(IllegalStateException.class, bans::load);
        assertEquals("Bestehend", bans.get(player).reason()); assertEquals(1, bans.history().size());
        Files.writeString(directory.resolve("bans.yml"), player + ": {}\n" + player + ": {}\n");
        assertThrows(IllegalStateException.class, bans::load);
    }

    @Test void verlaufIstBegrenztUndVeralteteAufhebungenTreffenKeineNeuereStrafe() throws Exception {
        var entry = StrafVerlauf.neu(player, "SET", "*", 0, "Test", "Team");
        assertEquals(1000, StrafVerlauf.ergaenzen(java.util.Collections.nCopies(1000, entry), java.util.List.of(entry)).size());
        mutes.mute(player, "a", 0, "Alt", "Team"); var old = mutes.get(player);
        mutes.mute(player, "b", 0, "Neu", "Team");
        assertThrows(IllegalStateException.class, () -> mutes.unmute(player, "all", "Team", old));
        assertEquals("b", mutes.get(player).scope());
    }
}
