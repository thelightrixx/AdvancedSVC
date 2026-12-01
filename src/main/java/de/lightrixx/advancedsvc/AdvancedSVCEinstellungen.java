package de.lightrixx.advancedsvc;

import de.lightrixx.advancedsvc.util.TimeParser;
import org.bukkit.configuration.file.YamlConfiguration;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

final class AdvancedSVCEinstellungen {
    private AdvancedSVCEinstellungen() {}

    static YamlConfiguration laden(File file, InputStream defaults) {
        var yaml = new YamlConfiguration();
        var standard = new YamlConfiguration();
        try (var reader = new InputStreamReader(defaults, StandardCharsets.UTF_8)) {
            standard.load(reader);
            yaml = de.lightrixx.advancedsvc.store.YamlDateien.laden(file);
            if (yaml.getKeys(false).isEmpty()) throw new IllegalArgumentException("config.yml ist leer.");
            for (String key : standard.getKeys(false)) {
                if (key.equals("reasons")) continue;
                if (yaml.contains(key) && !yaml.isString(key)) {
                    throw new IllegalArgumentException(key + " muss Text enthalten.");
                }
            }
            yaml.setDefaults(standard);
            if (!yaml.isConfigurationSection("reasons") || yaml.getConfigurationSection("reasons").getKeys(false).size() > 32) throw new IllegalArgumentException("reasons muss höchstens 32 Textvorlagen enthalten.");
            for (String key : yaml.getConfigurationSection("reasons").getKeys(false)) {
                if (!key.matches("[a-z][a-z0-9_-]{0,31}") || !(yaml.get("reasons." + key) instanceof String text) || text.isBlank()
                        || text.length() > 1024 || text.codePoints().anyMatch(Character::isISOControl)) throw new IllegalArgumentException("Ungültige Grundvorlage: " + key);
            }
            String reason = yaml.getString("default-reason");
            if (reason == null || reason.length() > 1024 || reason.codePoints().anyMatch(Character::isISOControl)) throw new IllegalArgumentException("Ungültiger default-reason.");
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
