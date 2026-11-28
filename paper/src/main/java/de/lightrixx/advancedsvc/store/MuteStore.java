package de.lightrixx.advancedsvc.store;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.List;
import java.util.HashMap;
import java.util.UUID;

/**
 * Pro Spieler gilt ein Mute: für eine Gruppe oder mit Scope "*" überall.
 * expiresAt=0 bedeutet dauerhaft bis zum Aufheben.
 */
public final class MuteStore {

    public record MuteEntry(String scope, long expiresAt, String reason, String by) {
        public MuteEntry { new StrafVerlauf(new UUID(0, 0), new UUID(0, 0), "SET", 0, scope, expiresAt, reason, by); }
        public boolean expired(long now) {
            return expiresAt > 0 && expiresAt <= now;
        }
    }

    public static final String EVERYWHERE = "*";

    private final JavaPlugin plugin;
    public record Bestand(Map<UUID, MuteEntry> sperren, List<StrafVerlauf> verlauf) {
        public Bestand { sperren = Map.copyOf(sperren); verlauf = List.copyOf(verlauf); }
    }
    private volatile Bestand bestand = new Bestand(Map.of(), List.of());
    private File file;

    public MuteStore(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public synchronized void load() {
        bestand = readBestand();
    }

    public synchronized Map<UUID, MuteEntry> readEntries() { return readBestand().sperren(); }

    public synchronized Bestand readBestand() {
        file = new File(plugin.getDataFolder(), "mutes.yml");
        if (!file.exists()) {
            return new Bestand(Map.of(), List.of());
        }
        YamlConfiguration cfg = YamlDateien.laden(file);
        Map<UUID, MuteEntry> loaded = new HashMap<>();
        if (cfg.getKeys(false).size() > 10001) throw new IllegalStateException("Zu viele Voice-Strafen.");
        for (String key : cfg.getKeys(false)) {
            if (key.equals("_history")) continue;
            try {
                UUID id = UUID.fromString(key);
                if (!id.toString().equalsIgnoreCase(key) || !cfg.isConfigurationSection(key)) {
                    throw new IllegalArgumentException("Ungültiger Strafeneintrag: " + key);
                }
                String scope = YamlDateien.text(cfg, key + ".scope", EVERYWHERE);
                long expires = YamlDateien.ablauf(cfg, key);
                String reason = YamlDateien.text(cfg, key + ".reason", "");
                String by = YamlDateien.text(cfg, key + ".by", "");
                loaded.put(id, new MuteEntry(normalizeScope(scope), expires, reason, by));
            } catch (IllegalArgumentException failure) {
                throw new IllegalStateException("mutes.yml enthält einen ungültigen Eintrag: " + key + ". Datei und bisheriger Speicherstand bleiben erhalten.", failure);
            }
        }
        try { return new Bestand(loaded, StrafVerlauf.lesen(cfg)); }
        catch (IllegalArgumentException failure) { throw new IllegalStateException("Ungültiger Strafverlauf; Datei und aktiver Stand bleiben erhalten.", failure); }
    }

    public synchronized void useLoadedEntries(Map<UUID, MuteEntry> loaded) {
        bestand = new Bestand(loaded, bestand.verlauf());
    }

    public synchronized void useLoadedBestand(Bestand loaded) { bestand = java.util.Objects.requireNonNull(loaded); }
    public List<StrafVerlauf> history() { return bestand.verlauf(); }

    public synchronized void save() {
        persist(bestand.sperren(), bestand.verlauf());
    }

    private void persist(Map<UUID, MuteEntry> pending, List<StrafVerlauf> history) {
        Map<UUID, MuteEntry> next = Map.copyOf(pending);
        if (file == null) {
            file = new File(plugin.getDataFolder(), "mutes.yml");
        }
        YamlConfiguration cfg = new YamlConfiguration();
        for (Map.Entry<UUID, MuteEntry> e : next.entrySet()) {
            String key = e.getKey().toString();
            cfg.set(key + ".scope", e.getValue().scope());
            cfg.set(key + ".expiresAt", e.getValue().expiresAt());
            cfg.set(key + ".reason", e.getValue().reason());
            cfg.set(key + ".by", e.getValue().by());
        }
        StrafVerlauf.schreiben(cfg, history);
        try {
            YamlDateien.speichern(cfg, file);
        } catch (IOException e) {
            plugin.getSLF4JLogger().warn("mutes.yml konnte nicht gespeichert werden. Die Änderung wurde verworfen.", e);
            throw new IllegalStateException("Voice-Strafen konnten nicht dauerhaft gespeichert werden.", e);
        }
        bestand = new Bestand(next, history);
    }

    public static String normalizeScope(String scope) {
        if (scope == null || scope.isBlank()) {
            return EVERYWHERE;
        }
        String s = scope.trim();
        if (s.equalsIgnoreCase("everywhere") || s.equals("*") || s.equalsIgnoreCase("all") || s.equalsIgnoreCase("global")) {
            return EVERYWHERE;
        }
        return s.toLowerCase(java.util.Locale.ROOT);
    }

    public static boolean isEverywhere(String scope) {
        return EVERYWHERE.equals(scope);
    }

    public synchronized void mute(UUID player, String scope, long expiresAt, String reason, String by) {
        Map<UUID, MuteEntry> pending = new HashMap<>(bestand.sperren());
        pending.put(player, new MuteEntry(normalizeScope(scope), expiresAt, reason == null ? "" : reason, by == null ? "" : by));
        var value = pending.get(player);
        persist(pending, StrafVerlauf.ergaenzen(bestand.verlauf(), List.of(StrafVerlauf.neu(player, "SET", value.scope(), value.expiresAt(), value.reason(), value.by()))));
    }

    public synchronized void mute(UUID player, String scope, long expiresAt, String reason, String by, MuteEntry expected) {
        if (!java.util.Objects.equals(get(player), expected)) throw new IllegalStateException("Der Mute wurde inzwischen geändert.");
        mute(player, scope, expiresAt, reason, by);
    }

    public synchronized boolean unmute(UUID player, String scope) { return unmute(player, scope, "Team"); }
    public synchronized boolean unmute(UUID player, String scope, String by) {
        MuteEntry current = bestand.sperren().get(player);
        if (current == null) {
            return false;
        }
        if (scope != null && scope.equalsIgnoreCase("all")) {
            return unmuteAll(player, by);
        }
        String norm = normalizeScope(scope);
        if (EVERYWHERE.equals(norm)) {
            // "everywhere" entfernt nur Everywhere-Mutes; für alles "all" nutzen.
            if (EVERYWHERE.equals(current.scope())) {
                return unmuteAll(player, by);
            }
            return false;
        }
        if (current.scope().equals(norm)) {
            return unmuteAll(player, by);
        }
        return false;
    }

    public synchronized boolean unmute(UUID player, String scope, String by, MuteEntry expected) {
        if (!java.util.Objects.equals(get(player), expected)) throw new IllegalStateException("Der Mute wurde inzwischen geändert.");
        return unmute(player, scope, by);
    }

    public synchronized boolean unmuteAll(UUID player) { return unmuteAll(player, "Team"); }
    public synchronized boolean unmuteAll(UUID player, String by) {
        Map<UUID, MuteEntry> pending = new HashMap<>(bestand.sperren());
        MuteEntry old = pending.remove(player);
        boolean removed = old != null;
        if (removed) {
            persist(pending, StrafVerlauf.ergaenzen(bestand.verlauf(), List.of(StrafVerlauf.neu(player, "REMOVE", old.scope(), old.expiresAt(), old.reason(), by))));
        }
        return removed;
    }

    public MuteEntry get(UUID player) {
        MuteEntry e = bestand.sperren().get(player);
        return e != null && e.expired(System.currentTimeMillis()) ? null : e;
    }

    public Map<UUID, MuteEntry> snapshot() {
        long now = System.currentTimeMillis();
        Map<UUID, MuteEntry> active = new HashMap<>(bestand.sperren());
        active.values().removeIf(entry -> entry.expired(now));
        return Map.copyOf(active);
    }

    public synchronized void purgeExpired() {
        long now = System.currentTimeMillis();
        Map<UUID, MuteEntry> pending = new HashMap<>(bestand.sperren());
        var expired = pending.entrySet().stream().filter(e -> e.getValue().expired(now))
                .map(e -> StrafVerlauf.neu(e.getKey(), "EXPIRE", e.getValue().scope(), e.getValue().expiresAt(), e.getValue().reason(), "Ablauf")).toList();
        boolean changed = pending.entrySet().removeIf(e -> e.getValue().expired(now));
        if (changed) {
            persist(pending, StrafVerlauf.ergaenzen(bestand.verlauf(), expired));
        }
    }
}
