package de.lightrixx.advancedsvc.store;

import org.bukkit.configuration.file.YamlConfiguration;
import java.util.*;

public record StrafVerlauf(UUID id, UUID spieler, String aktion, long zeit, String bereich, long ende, String grund, String von) {
    public static final int LIMIT = 1000;
    public StrafVerlauf {
        Objects.requireNonNull(id); Objects.requireNonNull(spieler);
        if (!Set.of("SET", "REMOVE", "EXPIRE").contains(aktion) || zeit < 0 || ende < 0) throw new IllegalArgumentException("Ungültiger Verlaufseintrag.");
        text(bereich, 128); text(grund, 1024); text(von, 128);
    }
    private static void text(String value, int limit) {
        if (value == null || value.length() > limit || value.codePoints().anyMatch(Character::isISOControl)) throw new IllegalArgumentException("Ungültiger Text im Strafverlauf.");
    }
    public static StrafVerlauf neu(UUID spieler, String aktion, String bereich, long ende, String grund, String von) {
        return new StrafVerlauf(UUID.randomUUID(), spieler, aktion, System.currentTimeMillis(), bereich, ende, grund, von);
    }
    public static List<StrafVerlauf> ergaenzen(List<StrafVerlauf> vorher, Collection<StrafVerlauf> neu) {
        var result = new ArrayList<>(vorher); result.addAll(neu);
        return List.copyOf(result.subList(Math.max(0, result.size() - LIMIT), result.size()));
    }
    public static List<StrafVerlauf> lesen(YamlConfiguration yaml) {
        Object raw = yaml.get("_history");
        if (raw == null) return List.of();
        if (!(raw instanceof List<?> rows) || rows.size() > LIMIT) throw new IllegalArgumentException("Ungültiger Abschnitt _history.");
        var result = new ArrayList<StrafVerlauf>(); var ids = new HashSet<UUID>();
        for (Object row : rows) {
            if (!(row instanceof Map<?, ?> map)) throw new IllegalArgumentException("Verlaufseintrag erwartet.");
            var entry = new StrafVerlauf(uuid(map.get("id")), uuid(map.get("player")), string(map, "action"), number(map, "time"), string(map, "scope"), number(map, "expiresAt"), string(map, "reason"), string(map, "by"));
            if (!ids.add(entry.id())) throw new IllegalArgumentException("Doppelte Verlaufskennung.");
            result.add(entry);
        }
        return List.copyOf(result);
    }
    private static UUID uuid(Object raw) {
        if (!(raw instanceof String text)) throw new IllegalArgumentException("UUID erwartet.");
        UUID value = UUID.fromString(text);
        if (!value.toString().equalsIgnoreCase(text)) throw new IllegalArgumentException("Ungültige UUID.");
        return value;
    }
    private static String string(Map<?, ?> row, String key) {
        if (!(row.get(key) instanceof String text)) throw new IllegalArgumentException("Text fehlt: " + key);
        return text;
    }
    private static long number(Map<?, ?> row, String key) {
        Object value = row.get(key);
        if (!(value instanceof Integer || value instanceof Long)) throw new IllegalArgumentException("Ganzzahl fehlt: " + key);
        return ((Number) value).longValue();
    }
    public static void schreiben(YamlConfiguration yaml, List<StrafVerlauf> entries) {
        yaml.set("_history", entries.stream().map(e -> Map.of("id", e.id.toString(), "player", e.spieler.toString(), "action", e.aktion, "time", e.zeit, "scope", e.bereich, "expiresAt", e.ende, "reason", e.grund, "by", e.von)).toList());
    }
}
