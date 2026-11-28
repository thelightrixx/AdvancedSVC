package de.lightrixx.vcextension.store;

import org.bukkit.configuration.file.YamlConfiguration;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

/** Strikte Leseprüfung und Dateiersatz mit Vorgängersicherung statt Überschreiben. */
public final class YamlDateien {
    private YamlDateien() {
    }

    public static YamlConfiguration laden(File file) {
        var yaml = new YamlConfiguration();
        try {
            yaml.load(file);
            return yaml;
        } catch (Exception failure) {
            throw new IllegalStateException("Ungültige YAML-Datei bleibt unverändert: " + file, failure);
        }
    }

    public static void speichern(YamlConfiguration yaml, File file) throws IOException {
        var target = file.toPath().toAbsolutePath().normalize();
        Files.createDirectories(target.getParent());
        var temporary = Files.createTempFile(target.getParent(), target.getFileName().toString(), ".tmp");
        try {
            Files.writeString(temporary, yaml.saveToString(), StandardCharsets.UTF_8, StandardOpenOption.WRITE,
                    StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.SYNC);
            if (Files.exists(target)) {
                Files.copy(target, target.resolveSibling(target.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
            }
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException failure) {
                LoggerFactory.getLogger(YamlDateien.class).warn("Atomarer Dateiersatz nicht verfügbar: {}", target);
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
