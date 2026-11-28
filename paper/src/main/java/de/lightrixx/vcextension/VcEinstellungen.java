package de.lightrixx.vcextension;

import de.lightrixx.vcextension.util.TimeParser;
import org.bukkit.configuration.file.YamlConfiguration;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

final class VcEinstellungen {
    private VcEinstellungen() {}

    static YamlConfiguration laden(File file, InputStream defaults) {
        var yaml = new YamlConfiguration();
        var standard = new YamlConfiguration();
        try (var reader = new InputStreamReader(defaults, StandardCharsets.UTF_8)) {
            standard.load(reader);
            yaml.load(file);
            for (String key : standard.getKeys(false)) {
                if (yaml.contains(key) && !yaml.isString(key)) {
                    throw new IllegalArgumentException(key + " muss Text enthalten.");
                }
            }
            yaml.setDefaults(standard);
            var parser = new TimeParser();
            for (String key : new String[]{"default-ban-duration", "max-ban-duration"}) {
                if (parser.parse(yaml.getString(key)) instanceof TimeParser.Result.Invalid) {
                    throw new IllegalArgumentException("Ungültige Dauer in " + key);
                }
            }
            return yaml;
        } catch (Exception failure) {
            throw new IllegalStateException("config.yml konnte nicht geladen werden. Die bisherigen Einstellungen gelten weiter.", failure);
        }
    }
}
