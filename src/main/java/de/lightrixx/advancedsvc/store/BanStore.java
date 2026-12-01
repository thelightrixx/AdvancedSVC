package de.lightrixx.advancedsvc.store;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.List;
import java.util.HashMap;
import java.util.UUID;

/** Voice-Bans sperren Sprache und Gruppenbeitritte. expiresAt=0 bedeutet dauerhaft. */
public final class BanStore {

    public record BanEntry(long expiresAt, String reason, String by) {
        public BanEntry { new StrafVerlauf(new UUID(0, 0), new UUID(0, 0), "SET", 0, "*", expiresAt, reason, by); }
        public boolean expired(long now) {
            return expiresAt > 0 && expiresAt <= now;
        }

        public boolean permanent() {
            return expiresAt <= 0;
        }
    }

    private final JavaPlugin plugin;
    public record Bestand(Map<UUID, BanEntry> sperren, List<StrafVerlauf> verlauf) {
        public Bestand { sperren = Map.copyOf(sperren); verlauf = List.copyOf(verlauf); }
    }
    private volatile Bestand bestand = new Bestand(Map.of(), List.of());
    private File file;

    public BanStore(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public synchronized void load() {
        bestand = readBestand();
    }

    public synchronized Map<UUID, BanEntry> readEntries() { return readBestand().sperren(); }

    public synchronized Bestand readBestand() {
        file = new File(plugin.getDataFolder(), "bans.yml");
        if (!file.exists()) {
            return new Bestand(Map.of(), List.of());
        }
        YamlConfiguration cfg = YamlDateien.laden(file);
        Map<UUID, BanEntry> loaded = new HashMap<>();
        if (cfg.getKeys(false).size() > 10001) throw new IllegalStateException("Zu viele Voice-Strafen.");
        for (String key : cfg.getKeys(false)) {
            if (key.equals("_history")) continue;
            try {
                UUID id = UUID.fromString(key);
                if (!id.toString().equalsIgnoreCase(key) || !cfg.isConfigurationSection(key)) {
                    throw new IllegalArgumentException("Ungültiger Strafeneintrag: " + key);
                }
                long expires = YamlDateien.ablauf(cfg, key);
                String reason = YamlDateien.text(cfg, key + ".reason", "");
                String by = YamlDateien.text(cfg, key + ".by", "");
                loaded.put(id, new BanEntry(expires, reason, by));
            } catch (IllegalArgumentException failure) {
                throw new IllegalStateException("bans.yml enthält einen ungültigen Eintrag: " + key + ". Datei und bisheriger Speicherstand bleiben erhalten.", failure);
            }
        }
        try { return new Bestand(loaded, StrafVerlauf.lesen(cfg)); }
        catch (IllegalArgumentException failure) { throw new IllegalStateException("Ungültiger Strafverlauf; Datei und aktiver Stand bleiben erhalten.", failure); }
    }

    public synchronized void useLoadedEntries(Map<UUID, BanEntry> loaded) {
        bestand = new Bestand(loaded, bestand.verlauf());
    }

    public synchronized void useLoadedBestand(Bestand loaded) { bestand = java.util.Objects.requireNonNull(loaded); }
    public List<StrafVerlauf> history() { return bestand.verlauf(); }

    public synchronized void save() {
        persist(bestand.sperren(), bestand.verlauf());
    }

    private void persist(Map<UUID, BanEntry> pending, List<StrafVerlauf> history) {
        Map<UUID, BanEntry> next = Map.copyOf(pending);
        if (file == null) {
            file = new File(plugin.getDataFolder(), "bans.yml");
        }
        YamlConfiguration cfg = new YamlConfiguration();
        for (Map.Entry<UUID, BanEntry> e : next.entrySet()) {
            String key = e.getKey().toString();
            cfg.set(key + ".expiresAt", e.getValue().expiresAt());
            cfg.set(key + ".reason", e.getValue().reason());
            cfg.set(key + ".by", e.getValue().by());
        }
        StrafVerlauf.schreiben(cfg, history);
        try {
            YamlDateien.speichern(cfg, file);
        } catch (IOException e) {
            plugin.getSLF4JLogger().warn("bans.yml konnte nicht gespeichert werden. Die Änderung wurde verworfen.", e);
            throw new IllegalStateException("Voice-Strafen konnten nicht dauerhaft gespeichert werden.", e);
        }
        // Der Voice-Paketpfad sieht erst nach erfolgreicher Speicherung den neuen Stand.
        bestand = new Bestand(next, history);
    }

    public synchronized void ban(UUID player, long expiresAt, String reason, String by) {
        Map<UUID, BanEntry> pending = new HashMap<>(bestand.sperren());
        pending.put(player, new BanEntry(expiresAt, reason == null ? "" : reason, by == null ? "" : by));
        var value = pending.get(player);
        persist(pending, StrafVerlauf.ergaenzen(bestand.verlauf(), List.of(StrafVerlauf.neu(player, "SET", "*", value.expiresAt(), value.reason(), value.by()))));
    }

    public synchronized void banIfAbsent(UUID player, long expiresAt, String reason, String by) {
        if (get(player) != null) throw new IllegalStateException("Der Spieler hat inzwischen bereits einen Voice-Ban.");
        ban(player, expiresAt, reason, by);
    }

    public synchronized boolean unban(UUID player) { return unban(player, "Team"); }
    public synchronized boolean unban(UUID player, String by) {
        Map<UUID, BanEntry> pending = new HashMap<>(bestand.sperren());
        BanEntry old = pending.remove(player);
        boolean removed = old != null;
        if (removed) {
            persist(pending, StrafVerlauf.ergaenzen(bestand.verlauf(), List.of(StrafVerlauf.neu(player, "REMOVE", "*", old.expiresAt(), old.reason(), by))));
        }
        return removed;
    }

    public synchronized boolean unban(UUID player, String by, BanEntry expected) {
        if (!java.util.Objects.equals(get(player), expected)) throw new IllegalStateException("Der Ban wurde inzwischen geändert.");
        return unban(player, by);
    }

    public BanEntry get(UUID player) {
        BanEntry e = bestand.sperren().get(player);
        return e != null && e.expired(System.currentTimeMillis()) ? null : e;
    }

    public boolean isBanned(UUID player) {
        return get(player) != null;
    }

    public Map<UUID, BanEntry> snapshot() {
        long now = System.currentTimeMillis();
        Map<UUID, BanEntry> active = new HashMap<>(bestand.sperren());
        active.values().removeIf(entry -> entry.expired(now));
        return Map.copyOf(active);
    }

    public synchronized void purgeExpired() {
        long now = System.currentTimeMillis();
        Map<UUID, BanEntry> pending = new HashMap<>(bestand.sperren());
        var expired = pending.entrySet().stream().filter(e -> e.getValue().expired(now))
                .map(e -> StrafVerlauf.neu(e.getKey(), "EXPIRE", "*", e.getValue().expiresAt(), e.getValue().reason(), "Ablauf")).toList();
        boolean changed = pending.entrySet().removeIf(e -> e.getValue().expired(now));
        if (changed) {
            persist(pending, StrafVerlauf.ergaenzen(bestand.verlauf(), expired));
        }
    }
}
