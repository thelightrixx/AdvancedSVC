package de.lightrixx.vcextension.store;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Speichert Voice-Mutes.
 * Key: Spieler-UUID. Value: MuteEintrag mit Scope (Gruppenname klein geschrieben oder "*").
 * Scope "*" = everywhere (Proximity + alle Gruppen).
 * Optional: Ablaufzeit (0 = permanent bis unmute).
 */
public final class MuteStore {

    public record MuteEntry(String scope, long expiresAt, String reason, String by) {
        public boolean expired(long now) {
            return expiresAt > 0 && expiresAt <= now;
        }
    }

    public static final String EVERYWHERE = "*";

    private final JavaPlugin plugin;
    private final Map<UUID, MuteEntry> mutes = new ConcurrentHashMap<>();
    private File file;

    public MuteStore(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public synchronized void load() {
        file = new File(plugin.getDataFolder(), "mutes.yml");
        mutes.clear();
        if (!file.exists()) {
            return;
        }
        YamlConfiguration cfg = YamlDateien.laden(file);
        for (String key : cfg.getKeys(false)) {
            try {
                UUID id = UUID.fromString(key);
                String scope = cfg.getString(key + ".scope", EVERYWHERE);
                long expires = cfg.getLong(key + ".expiresAt", 0L);
                String reason = cfg.getString(key + ".reason", "");
                String by = cfg.getString(key + ".by", "");
                mutes.put(id, new MuteEntry(normalizeScope(scope), expires, reason, by));
            } catch (IllegalArgumentException failure) {
                plugin.getSLF4JLogger().warn("Ungültiger UUID-Eintrag wird übersprungen: {}", key, failure);
            }
        }
        purgeExpired();
    }

    public synchronized void save() {
        if (file == null) {
            file = new File(plugin.getDataFolder(), "mutes.yml");
        }
        YamlConfiguration cfg = new YamlConfiguration();
        for (Map.Entry<UUID, MuteEntry> e : mutes.entrySet()) {
            String key = e.getKey().toString();
            cfg.set(key + ".scope", e.getValue().scope());
            cfg.set(key + ".expiresAt", e.getValue().expiresAt());
            cfg.set(key + ".reason", e.getValue().reason());
            cfg.set(key + ".by", e.getValue().by());
        }
        try {
            YamlDateien.speichern(cfg, file);
        } catch (IOException e) {
            plugin.getSLF4JLogger().warn("mutes.yml konnte nicht gespeichert werden: " + e.getMessage());
            throw new IllegalStateException("Voice-Strafen konnten nicht dauerhaft gespeichert werden.", e);
        }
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
        mutes.put(player, new MuteEntry(normalizeScope(scope), expiresAt, reason == null ? "" : reason, by == null ? "" : by));
        save();
    }

    public synchronized boolean unmute(UUID player, String scope) {
        MuteEntry current = mutes.get(player);
        if (current == null) {
            return false;
        }
        if (scope != null && scope.equalsIgnoreCase("all")) {
            mutes.remove(player);
            save();
            return true;
        }
        String norm = normalizeScope(scope);
        if (EVERYWHERE.equals(norm)) {
            // "everywhere" entfernt nur Everywhere-Mutes; für alles "all" nutzen.
            if (EVERYWHERE.equals(current.scope())) {
                mutes.remove(player);
                save();
                return true;
            }
            return false;
        }
        if (current.scope().equals(norm)) {
            mutes.remove(player);
            save();
            return true;
        }
        return false;
    }

    public boolean unmuteAll(UUID player) {
        boolean removed = mutes.remove(player) != null;
        if (removed) {
            save();
        }
        return removed;
    }

    public MuteEntry get(UUID player) {
        MuteEntry e = mutes.get(player);
        return e != null && e.expired(System.currentTimeMillis()) ? null : e;
    }

    public Map<UUID, MuteEntry> snapshot() {
        purgeExpired();
        return Map.copyOf(mutes);
    }

    public synchronized void purgeExpired() {
        long now = System.currentTimeMillis();
        boolean changed = mutes.entrySet().removeIf(e -> e.getValue().expired(now));
        if (changed) {
            save();
        }
    }
}
