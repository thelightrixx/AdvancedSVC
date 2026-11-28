package de.lightrixx.vcextension.store;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.HashMap;
import java.util.UUID;

/**
 * Pro Spieler gilt ein Mute: für eine Gruppe oder mit Scope "*" überall.
 * expiresAt=0 bedeutet dauerhaft bis zum Aufheben.
 */
public final class MuteStore {

    public record MuteEntry(String scope, long expiresAt, String reason, String by) {
        public boolean expired(long now) {
            return expiresAt > 0 && expiresAt <= now;
        }
    }

    public static final String EVERYWHERE = "*";

    private final JavaPlugin plugin;
    private volatile Map<UUID, MuteEntry> mutes = Map.of();
    private File file;

    public MuteStore(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public synchronized void load() {
        mutes = readEntries();
    }

    public synchronized Map<UUID, MuteEntry> readEntries() {
        file = new File(plugin.getDataFolder(), "mutes.yml");
        if (!file.exists()) {
            return Map.of();
        }
        YamlConfiguration cfg = YamlDateien.laden(file);
        Map<UUID, MuteEntry> loaded = new HashMap<>();
        for (String key : cfg.getKeys(false)) {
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
        return Map.copyOf(loaded);
    }

    public synchronized void useLoadedEntries(Map<UUID, MuteEntry> loaded) {
        mutes = Map.copyOf(loaded);
    }

    public synchronized void save() {
        persist(mutes);
    }

    private void persist(Map<UUID, MuteEntry> pending) {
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
        try {
            YamlDateien.speichern(cfg, file);
        } catch (IOException e) {
            plugin.getSLF4JLogger().warn("mutes.yml konnte nicht gespeichert werden. Die Änderung wurde verworfen.", e);
            throw new IllegalStateException("Voice-Strafen konnten nicht dauerhaft gespeichert werden.", e);
        }
        mutes = next;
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
        Map<UUID, MuteEntry> pending = new HashMap<>(mutes);
        pending.put(player, new MuteEntry(normalizeScope(scope), expiresAt, reason == null ? "" : reason, by == null ? "" : by));
        persist(pending);
    }

    public synchronized boolean unmute(UUID player, String scope) {
        MuteEntry current = mutes.get(player);
        if (current == null) {
            return false;
        }
        if (scope != null && scope.equalsIgnoreCase("all")) {
            return unmuteAll(player);
        }
        String norm = normalizeScope(scope);
        if (EVERYWHERE.equals(norm)) {
            // "everywhere" entfernt nur Everywhere-Mutes; für alles "all" nutzen.
            if (EVERYWHERE.equals(current.scope())) {
                return unmuteAll(player);
            }
            return false;
        }
        if (current.scope().equals(norm)) {
            return unmuteAll(player);
        }
        return false;
    }

    public synchronized boolean unmuteAll(UUID player) {
        Map<UUID, MuteEntry> pending = new HashMap<>(mutes);
        boolean removed = pending.remove(player) != null;
        if (removed) {
            persist(pending);
        }
        return removed;
    }

    public MuteEntry get(UUID player) {
        MuteEntry e = mutes.get(player);
        return e != null && e.expired(System.currentTimeMillis()) ? null : e;
    }

    public Map<UUID, MuteEntry> snapshot() {
        long now = System.currentTimeMillis();
        Map<UUID, MuteEntry> active = new HashMap<>(mutes);
        active.values().removeIf(entry -> entry.expired(now));
        return Map.copyOf(active);
    }

    public synchronized void purgeExpired() {
        long now = System.currentTimeMillis();
        Map<UUID, MuteEntry> pending = new HashMap<>(mutes);
        boolean changed = pending.entrySet().removeIf(e -> e.getValue().expired(now));
        if (changed) {
            persist(pending);
        }
    }
}
