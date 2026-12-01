package de.lightrixx.advancedsvc.store;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class YamlDateienTest {
    @TempDir
    Path directory;

    @Test
    void erhaeltDenVorgaengerUndLaesstKeineTemporaerenDateienZurueck() throws Exception {
        var file = directory.resolve("bans.yml");
        var yaml = new YamlConfiguration();
        yaml.set("reason", "Erster Stand");
        YamlDateien.speichern(yaml, file.toFile());
        String previous = Files.readString(file);
        yaml.set("reason", "Zweiter Stand");
        YamlDateien.speichern(yaml, file.toFile());
        assertEquals(previous, Files.readString(directory.resolve("bans.yml.bak")));
        assertEquals("Zweiter Stand", YamlDateien.laden(file.toFile()).getString("reason"));
        try (var entries = Files.list(directory)) {
            assertTrue(entries.noneMatch(path -> path.toString().endsWith(".tmp")));
        }
    }

    @Test
    void lehntDefekteDateienOhneDatenverlustAb() throws Exception {
        var file = directory.resolve("bans.yml");
        String damaged = "bans: [unterbrochen";
        Files.writeString(file, damaged);
        assertThrows(IllegalStateException.class, () -> YamlDateien.laden(file.toFile()));
        assertEquals(damaged, Files.readString(file));
    }

    @Test void zuGrosseUtf8DatenErhaltenDateiUndSicherung() throws Exception {
        var file = directory.resolve("gross.yml"); var yaml = new YamlConfiguration();
        yaml.set("wert", "erster"); YamlDateien.speichern(yaml, file.toFile());
        yaml.set("wert", "zweiter"); YamlDateien.speichern(yaml, file.toFile());
        String old = Files.readString(file), backup = Files.readString(directory.resolve("gross.yml.bak"));
        yaml.set("wert", "ä".repeat(2 * 1024 * 1024));
        assertThrows(java.io.IOException.class, () -> YamlDateien.speichern(yaml, file.toFile()));
        assertEquals(old, Files.readString(file)); assertEquals(backup, Files.readString(directory.resolve("gross.yml.bak")));
        assertEquals("zweiter", YamlDateien.laden(file.toFile()).getString("wert"));
    }

    @Test void gueltigeDateienZwischenDreiUndVierMiBBleibenNachNeustartLesbar() throws Exception {
        var file = directory.resolve("lesbar.yml"); var yaml = new YamlConfiguration();
        String value = "a".repeat(3 * 1024 * 1024 + 16); yaml.set("wert", value);
        YamlDateien.speichern(yaml, file.toFile());
        assertEquals(value, YamlDateien.laden(file.toFile()).getString("wert"));
    }
}
