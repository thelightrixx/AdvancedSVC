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

/** Liest YAML ohne stillen Fallback und sichert beim Speichern die vorherige Datei. */
public final class YamlDateien {
    private static final int MAX_BYTES = 4 * 1024 * 1024;
    private YamlDateien() {
    }

    public static YamlConfiguration laden(File file) {
        var yaml = new YamlConfiguration();
        try {
            if (Files.size(file.toPath()) > MAX_BYTES) throw new IOException("YAML-Datei größer als 4 MiB.");
            String text = Files.readString(file.toPath(), StandardCharsets.UTF_8);
            var options = new org.yaml.snakeyaml.LoaderOptions();
            options.setAllowDuplicateKeys(false); options.setMaxAliasesForCollections(0); options.setCodePointLimit(MAX_BYTES);
            new org.yaml.snakeyaml.Yaml(new org.yaml.snakeyaml.constructor.SafeConstructor(options)).load(text);
            yaml.options().codePointLimit(MAX_BYTES);
            yaml.loadFromString(text);
            return yaml;
        } catch (Exception failure) {
            throw new IllegalStateException("Ungültige YAML-Datei bleibt unverändert: " + file, failure);
        }
    }

    public static void speichern(YamlConfiguration yaml, File file) throws IOException {
        byte[] content = yaml.saveToString().getBytes(StandardCharsets.UTF_8);
        if (content.length > MAX_BYTES) throw new IOException("YAML-Datei würde größer als 4 MiB; bisheriger Stand und Sicherung bleiben erhalten: " + file);
        var target = file.toPath().toAbsolutePath().normalize();
        Files.createDirectories(target.getParent());
        var temporary = Files.createTempFile(target.getParent(), target.getFileName().toString(), ".tmp");
        try {
            Files.write(temporary, content, StandardOpenOption.WRITE,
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

    static String text(YamlConfiguration yaml, String key, String fallback) {
        if (!yaml.contains(key)) {
            return fallback;
        }
        if (!yaml.isString(key)) {
            throw new IllegalArgumentException("Hier wird Text erwartet: " + key);
        }
        return yaml.getString(key);
    }

    static long ablauf(YamlConfiguration yaml, String key) {
        String path = key + ".expiresAt";
        if (yaml.contains(path) && !yaml.isLong(path) && !yaml.isInt(path)) {
            throw new IllegalArgumentException("Ungültiger Ablaufzeitpunkt: " + path);
        }
        return yaml.getLong(path, 0L);
    }
}
