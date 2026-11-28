package de.lightrixx.vcextension;

import de.lightrixx.vcextension.text.Nachrichten;
import de.lightrixx.vcextension.command.AdminjoinCommand;
import de.lightrixx.vcextension.command.BanCommand;
import de.lightrixx.vcextension.command.KickCommand;
import de.lightrixx.vcextension.command.ListCommand;
import de.lightrixx.vcextension.command.MuteCommand;
import de.lightrixx.vcextension.command.ReloadCommand;
import de.lightrixx.vcextension.command.StatusCommand;
import de.lightrixx.vcextension.command.UnbanCommand;
import de.lightrixx.vcextension.command.UnmuteCommand;
import de.lightrixx.vcextension.store.BanStore;
import de.lightrixx.vcextension.store.MuteStore;
import de.lightrixx.vcextension.util.TimeParser;
import de.lightrixx.vcextension.voice.VoiceManager;
import de.maxhenkel.voicechat.api.BukkitVoicechatService;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import net.kyori.adventure.text.Component;
import de.lightrixx.vcextension.store.YamlDateien;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Hauptklasse der Simple-Voice-Chat-Admin-Erweiterung. */
public final class VcExtensionPlugin extends JavaPlugin implements Listener {

    private MuteStore muteStore;
    private BanStore banStore;
    private VoiceManager voiceManager;
    private final TimeParser timeParser = new TimeParser();
    private final Map<UUID, String> nameCache = new ConcurrentHashMap<>();
    private File namesFile;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getDataFolder().mkdirs();

        muteStore = new MuteStore(this);
        muteStore.load();
        banStore = new BanStore(this);
        banStore.load();
        loadNameCache();

        voiceManager = new VoiceManager(this, muteStore, banStore);
        voiceManager.setLogger(s -> getSLF4JLogger().info(s));

        // Nach Voicechat-Serverstart abgelaufene Einträge sofort säubern.
        voiceManager.setOnReady(() -> {
            muteStore.purgeExpired();
            banStore.purgeExpired();
        });

        // Beim Bukkit-Service registrieren (depend: [voicechat] sorgt für Ladereihenfolge).
        try {
            BukkitVoicechatService service = getServer().getServicesManager().load(BukkitVoicechatService.class);
            if (service != null) {
                service.registerPlugin(voiceManager.createPlugin());
                getSLF4JLogger().info("Beim Voicechat-Service registriert.");
            } else {
                getSLF4JLogger().warn("BukkitVoicechatService nicht gefunden – Simple Voice Chat fehlt?");
            }
        } catch (NoClassDefFoundError | Exception e) {
            getSLF4JLogger().warn("Voicechat-API nicht verfügbar: " + e.getMessage());
        }

        AdminjoinCommand adminjoin = new AdminjoinCommand(this);
        MuteCommand mute = new MuteCommand(this);
        UnmuteCommand unmute = new UnmuteCommand(this);
        KickCommand kick = new KickCommand(this);
        BanCommand ban = new BanCommand(this);
        UnbanCommand unban = new UnbanCommand(this);
        ListCommand list = new ListCommand(this);
        StatusCommand status = new StatusCommand(this);
        ReloadCommand reload = new ReloadCommand(this);

        register("vc-adminjoin", adminjoin);
        register("vc-mute", mute);
        register("vc-unmute", unmute);
        register("vc-kick", kick);
        register("vc-ban", ban);
        register("vc-unban", unban);
        register("vc-list", list);
        register("vc-status", status);
        register("vc-reload", reload);

        getServer().getPluginManager().registerEvents(this, this);

        // Minütlicher Cleanup für abgelaufene Mutes/Bans.
        getServer().getScheduler().runTaskTimerAsynchronously(this, () -> {
            try {
                muteStore.purgeExpired();
                banStore.purgeExpired();
            } catch (Exception e) {
                getSLF4JLogger().warn("Cleanup fehlgeschlagen: " + e.getMessage());
            }
        }, 1200L, 1200L);

        getSLF4JLogger().info("VcExtension aktiviert.");
    }

    @Override
    public void onDisable() {
        if (voiceManager != null) {
            voiceManager.clear();
        }
        getSLF4JLogger().info("VcExtension deaktiviert.");
    }

    private void register(String name, Object executor) {
        PluginCommand cmd = getCommand(name);
        if (cmd == null) {
            getSLF4JLogger().warn("Befehl '" + name + "' fehlt in plugin.yml.");
            return;
        }
        if (executor instanceof org.bukkit.command.CommandExecutor ce) {
            cmd.setExecutor(ce);
        }
        if (executor instanceof org.bukkit.command.TabCompleter tc) {
            cmd.setTabCompleter(tc);
        }
    }

    // ---------- Services ----------

    public MuteStore mutes() {
        return muteStore;
    }

    public BanStore bans() {
        return banStore;
    }

    public VoiceManager voice() {
        return voiceManager;
    }

    public TimeParser timeParser() {
        return timeParser;
    }

    public Component msg(String key) {
        String prefix = getConfig().getString("prefix", "");
        String raw = getConfig().getString(key, key);
        return Nachrichten.text((prefix + raw).replace("{prefix}", prefix));
    }

    public Component msg(String key, Map<String, String> placeholders) {
        Component result = msg(key);
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            String replacement = entry.getValue() == null ? "" : entry.getValue();
            result = result.replaceText(builder -> builder.matchLiteral("{" + entry.getKey() + "}")
                    .replacement(Component.text(replacement)));
        }
        return result;
    }

    public String defaultReason() {
        return getConfig().getString("default-reason", "Kein Grund angegeben");
    }

    // ---------- Spieler-Auflösung (online + offline) ----------

    /** Löst einen Namen zu UUID+OfflinePlayer auf (Cache + Bukkit-Suche). */
    @SuppressWarnings("deprecation")
    public OfflinePlayer resolve(String name) {
        if (name == null) {
            return null;
        }
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            remember(online.getUniqueId(), online.getName());
            return online;
        }
        // Case-insensitive Suche unter Online-Spielern
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getName().equalsIgnoreCase(name)) {
                remember(p.getUniqueId(), p.getName());
                return p;
            }
        }
        // Offline-Suche: erst Cache, dann Bukkit (hat Spieler je gespielt?)
        for (Map.Entry<UUID, String> e : nameCache.entrySet()) {
            if (e.getValue().equalsIgnoreCase(name)) {
                return Bukkit.getOfflinePlayer(e.getKey());
            }
        }
        OfflinePlayer off = Bukkit.getOfflinePlayer(name);
        if (off.hasPlayedBefore() || off.isOnline()) {
            if (off.getName() != null) {
                remember(off.getUniqueId(), off.getName());
            }
            return off;
        }
        return null;
    }

    public void remember(UUID id, String name) {
        if (id == null || name == null) {
            return;
        }
        String prev = nameCache.put(id, name);
        if (!name.equals(prev)) {
            saveNameCache();
        }
    }

    public String cachedName(UUID id) {
        String n = nameCache.get(id);
        if (n != null) {
            return n;
        }
        OfflinePlayer off = Bukkit.getOfflinePlayer(id);
        return off.getName() != null ? off.getName() : id.toString().substring(0, 8);
    }

    private void loadNameCache() {
        namesFile = new File(getDataFolder(), "names.yml");
        if (!namesFile.exists()) {
            return;
        }
        YamlConfiguration cfg = YamlDateien.laden(namesFile);
        for (String key : cfg.getKeys(false)) {
            try {
                nameCache.put(UUID.fromString(key), cfg.getString(key, key));
            } catch (IllegalArgumentException failure) {
                getSLF4JLogger().warn("Ungültiger UUID-Eintrag wird übersprungen: {}", key, failure);
            }
        }
    }

    private void saveNameCache() {
        if (namesFile == null) {
            namesFile = new File(getDataFolder(), "names.yml");
        }
        YamlConfiguration cfg = new YamlConfiguration();
        for (Map.Entry<UUID, String> e : nameCache.entrySet()) {
            cfg.set(e.getKey().toString(), e.getValue());
        }
        try {
            YamlDateien.speichern(cfg, namesFile);
        } catch (IOException e) {
            getSLF4JLogger().warn("names.yml konnte nicht gespeichert werden: " + e.getMessage());
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        remember(p.getUniqueId(), p.getName());
        // Gebannte/gemutete Spieler beim Join informieren (verzögert, damit Chat bereit ist).
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (!p.isOnline()) {
                return;
            }
            BanStore.BanEntry ban = banStore.get(p.getUniqueId());
            if (ban != null) {
                String until = ban.permanent() ? "permanent"
                        : de.lightrixx.vcextension.util.DurationFormat.formatUntil(ban.expiresAt());
                p.sendMessage(Nachrichten.text(msg("ban-target", Map.of(
                        "duration", until,
                        "reason", ban.reason().isEmpty() ? defaultReason() : ban.reason()))));
            } else {
                MuteStore.MuteEntry mute = mutes().get(p.getUniqueId());
                if (mute != null) {
                    p.sendMessage(Nachrichten.text(msg("mute-target", Map.of(
                            "scope", displayScope(mute.scope()),
                            "reason", mute.reason().isEmpty() ? defaultReason() : mute.reason()))));
                }
            }
        }, 40L);
    }

    public static String displayScope(String scope) {
        if (scope == null || scope.equals("*")) {
            return "überall";
        }
        return scope;
    }

    public static String scopeArg(String rawScope, String fallbackGroupName) {
        if (rawScope != null) {
            return rawScope;
        }
        return fallbackGroupName == null ? "*" : fallbackGroupName;
    }

    /** TabComplete-Helfer: passende Online-Namen. */
    public static List<String> completePlayers(String prefix) {
        List<String> out = new ArrayList<>();
        String low = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getName().toLowerCase(Locale.ROOT).startsWith(low)) {
                out.add(p.getName());
            }
        }
        return out;
    }
}
