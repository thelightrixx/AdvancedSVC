package de.lightrixx.vcextension.store;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.HashMap;
import java.util.UUID;

/** Voice-Bans sperren Sprache und Gruppenbeitritte. expiresAt=0 bedeutet dauerhaft. */
public final class BanStore {

    public record BanEntry(long expiresAt, String reason, String by) {
        public boolean expired(long now) {
            return expiresAt > 0 && expiresAt <= now;
        }

        public boolean permanent() {
            return expiresAt <= 0;
        }
    }

    private final JavaPlugin plugin;
    private volatile Map<UUID, BanEntry> bans = Map.of();
    private File file;

    public BanStore(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public synchronized void load() {
        bans = readEntries();
    }

    public synchronized Map<UUID, BanEntry> readEntries() {
        file = new File(plugin.getDataFolder(), "bans.yml");
        if (!file.exists()) {
            return Map.of();
        }
        YamlConfiguration cfg = YamlDateien.laden(file);
        Map<UUID, BanEntry> loaded = new HashMap<>();
        for (String key : cfg.getKeys(false)) {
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
        return Map.copyOf(loaded);
    }

    public synchronized void useLoadedEntries(Map<UUID, BanEntry> loaded) {
        bans = Map.copyOf(loaded);
    }

    public synchronized void save() {
        persist(bans);
    }

    private void persist(Map<UUID, BanEntry> pending) {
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
        try {
            YamlDateien.speichern(cfg, file);
        } catch (IOException e) {
            plugin.getSLF4JLogger().warn("bans.yml konnte nicht gespeichert werden. Die Änderung wurde verworfen.", e);
            throw new IllegalStateException("Voice-Strafen konnten nicht dauerhaft gespeichert werden.", e);
        }
        // Der Voice-Paketpfad sieht erst nach erfolgreicher Speicherung den neuen Stand.
        bans = next;
    }

    public synchronized void ban(UUID player, long expiresAt, String reason, String by) {
        Map<UUID, BanEntry> pending = new HashMap<>(bans);
        pending.put(player, new BanEntry(expiresAt, reason == null ? "" : reason, by == null ? "" : by));
        persist(pending);
    }

    public synchronized boolean unban(UUID player) {
        Map<UUID, BanEntry> pending = new HashMap<>(bans);
        boolean removed = pending.remove(player) != null;
        if (removed) {
            persist(pending);
        }
        return removed;
    }

    public BanEntry get(UUID player) {
        BanEntry e = bans.get(player);
        return e != null && e.expired(System.currentTimeMillis()) ? null : e;
    }

    public boolean isBanned(UUID player) {
        return get(player) != null;
    }

    public Map<UUID, BanEntry> snapshot() {
        long now = System.currentTimeMillis();
        Map<UUID, BanEntry> active = new HashMap<>(bans);
        active.values().removeIf(entry -> entry.expired(now));
        return Map.copyOf(active);
    }

    public synchronized void purgeExpired() {
        long now = System.currentTimeMillis();
        Map<UUID, BanEntry> pending = new HashMap<>(bans);
        boolean changed = pending.entrySet().removeIf(e -> e.getValue().expired(now));
        if (changed) {
            persist(pending);
        }
    }
}
