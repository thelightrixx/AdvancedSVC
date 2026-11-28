package de.lightrixx.vcextension.store;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Speichert zeitweise Voice-Bans (Sprechen + Gruppenbeitritt blockiert). expiresAt=0 → permanent. */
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
    private final Map<UUID, BanEntry> bans = new ConcurrentHashMap<>();
    private File file;

    public BanStore(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public synchronized void load() {
        file = new File(plugin.getDataFolder(), "bans.yml");
        bans.clear();
        if (!file.exists()) {
            return;
        }
        YamlConfiguration cfg = YamlDateien.laden(file);
        for (String key : cfg.getKeys(false)) {
            try {
                UUID id = UUID.fromString(key);
                long expires = cfg.getLong(key + ".expiresAt", 0L);
                String reason = cfg.getString(key + ".reason", "");
                String by = cfg.getString(key + ".by", "");
                bans.put(id, new BanEntry(expires, reason, by));
            } catch (IllegalArgumentException failure) {
                plugin.getSLF4JLogger().warn("Ungültiger UUID-Eintrag wird übersprungen: {}", key, failure);
            }
        }
        purgeExpired();
    }

    public synchronized void save() {
        if (file == null) {
            file = new File(plugin.getDataFolder(), "bans.yml");
        }
        YamlConfiguration cfg = new YamlConfiguration();
        for (Map.Entry<UUID, BanEntry> e : bans.entrySet()) {
            String key = e.getKey().toString();
            cfg.set(key + ".expiresAt", e.getValue().expiresAt());
            cfg.set(key + ".reason", e.getValue().reason());
            cfg.set(key + ".by", e.getValue().by());
        }
        try {
            YamlDateien.speichern(cfg, file);
        } catch (IOException e) {
            plugin.getSLF4JLogger().warn("bans.yml konnte nicht gespeichert werden: " + e.getMessage());
            throw new IllegalStateException("Voice-Strafen konnten nicht dauerhaft gespeichert werden.", e);
        }
    }

    public synchronized void ban(UUID player, long expiresAt, String reason, String by) {
        bans.put(player, new BanEntry(expiresAt, reason == null ? "" : reason, by == null ? "" : by));
        save();
    }

    public synchronized boolean unban(UUID player) {
        boolean removed = bans.remove(player) != null;
        if (removed) {
            save();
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
        purgeExpired();
        return Map.copyOf(bans);
    }

    public synchronized void purgeExpired() {
        long now = System.currentTimeMillis();
        boolean changed = bans.entrySet().removeIf(e -> e.getValue().expired(now));
        if (changed) {
            save();
        }
    }
}
