package de.lightrixx.advancedsvc;

import de.lightrixx.advancedsvc.text.Nachrichten;
import de.lightrixx.advancedsvc.command.AdminjoinCommand;
import de.lightrixx.advancedsvc.command.BanCommand;
import de.lightrixx.advancedsvc.command.KickCommand;
import de.lightrixx.advancedsvc.command.ListCommand;
import de.lightrixx.advancedsvc.command.MuteCommand;
import de.lightrixx.advancedsvc.command.ReloadCommand;
import de.lightrixx.advancedsvc.command.StatusCommand;
import de.lightrixx.advancedsvc.command.UnbanCommand;
import de.lightrixx.advancedsvc.command.UnmuteCommand;
import de.lightrixx.advancedsvc.store.BanStore;
import de.lightrixx.advancedsvc.store.MuteStore;
import de.lightrixx.advancedsvc.util.TimeParser;
import de.lightrixx.advancedsvc.voice.VoiceManager;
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
import de.lightrixx.advancedsvc.store.YamlDateien;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.HashMap;
import java.util.UUID;

/** Hauptklasse der Simple-Voice-Chat-Admin-Erweiterung. */
public final class AdvancedSVCPlugin extends JavaPlugin implements Listener {
    private de.lightrixx.advancedsvc.update.PluginUpdater updater;

    private MuteStore muteStore;
    private BanStore banStore;
    private VoiceManager voiceManager;
    private final TimeParser timeParser = new TimeParser();
    private volatile Map<UUID, String> nameCache = Map.of();
    private File namesFile;
    private volatile YamlConfiguration settings;
    private de.lightrixx.advancedsvc.store.AdvancedSVCAuftraege auftraege;
    private final java.util.concurrent.atomic.AtomicBoolean bereinigung = new java.util.concurrent.atomic.AtomicBoolean();

    @Override
    public void onEnable() {
        for (String zeile : de.lightrixx.advancedsvc.util.StartBanner.zeilen(getPluginMeta().getVersion(), getServer().getName())) {
            getSLF4JLogger().info(zeile);
        }
        saveDefaultConfig();
        reloadSettings();
        getDataFolder().mkdirs();

        muteStore = new MuteStore(this);
        muteStore.load();
        banStore = new BanStore(this);
        banStore.load();
        loadNameCache();
        auftraege = new de.lightrixx.advancedsvc.store.AdvancedSVCAuftraege();

        voiceManager = new VoiceManager(this, muteStore, banStore);
        voiceManager.setLogger(s -> getSLF4JLogger().info(s));

        // Nach Voicechat-Serverstart abgelaufene Einträge sofort säubern.
        voiceManager.setOnReady(this::saeubern);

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

        register("asvc-adminjoin", adminjoin);
        register("asvc-mute", mute);
        register("asvc-unmute", unmute);
        register("asvc-kick", kick);
        register("asvc-ban", ban);
        register("asvc-unban", unban);
        register("asvc-list", list);
        register("asvc-status", status);
        register("asvc-reload", reload);
        var verwaltung = new de.lightrixx.advancedsvc.command.VerwaltungCommand(this);
        register("advancedsvc", verwaltung);
        register("asvc-punishments", verwaltung);
        register("asvc-history", verwaltung);

        updater = de.lightrixx.advancedsvc.update.PluginUpdater.starten(this, getFile().toPath(), "advancedsvc", "advancedsvc.update");
        de.lightrixx.advancedsvc.command.FamilienBefehle.registrieren(this,
                (sender, key, werte) -> sender.sendMessage(msg(key, werte)));
        getServer().getPluginManager().registerEvents(this, this);

        // Dateiänderungen nicht auf dem Voice-Paketpfad ausführen.
        getServer().getScheduler().runTaskTimer(this, this::saeubern, 1200L, 1200L);

        getSLF4JLogger().info("AdvancedSVC aktiviert.");
    }

    @Override
    public void onDisable() {
        if (updater != null) updater.beenden();
        if (auftraege != null) {
            try { auftraege.close(); }
            catch (InterruptedException failure) { Thread.currentThread().interrupt(); getSLF4JLogger().error("Warten auf Voice-Speicheraufträge unterbrochen.", failure); }
            catch (IllegalStateException failure) { getSLF4JLogger().error("Voice-Speicheraufträge noch nicht beendet.", failure); }
        }
        if (voiceManager != null) {
            voiceManager.clear();
        }
        getSLF4JLogger().info("AdvancedSVC deaktiviert.");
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

    public YamlConfiguration settings() {
        return settings;
    }

    public void reloadSettings() {
        settings = AdvancedSVCEinstellungen.laden(new File(getDataFolder(), "config.yml"), getResource("config.yml"));
    }

    public void reloadAll() {
        // Erst alle Dateien lesen. Ein Fehler darf keine halbe Übernahme auslösen.
        var nextUpdates = updater == null ? null : updater.vorbereiten();
        var nextSettings = AdvancedSVCEinstellungen.laden(new File(getDataFolder(), "config.yml"), getResource("config.yml"));
        synchronized (muteStore) {
            synchronized (banStore) {
                var nextMutes = muteStore.readBestand();
                var nextBans = banStore.readBestand();
                muteStore.useLoadedBestand(nextMutes);
                banStore.useLoadedBestand(nextBans);
                settings = nextSettings;
                if (nextUpdates != null) updater.uebernehmen(nextUpdates);
            }
        }
    }

    public Component msg(String key) {
        String prefix = settings().getString("prefix", "");
        String raw = settings().getString(key, key);
        return Nachrichten.text((prefix + raw).replace("{prefix}", prefix));
    }

    public Component msg(String key, Map<String, String> placeholders) {
        String prefix = settings().getString("prefix", "");
        String raw = settings().getString(key, key);
        return Nachrichten.text((prefix + raw).replace("{prefix}", prefix), placeholders);
    }

    public String defaultReason() {
        return settings().getString("default-reason", "Kein Grund angegeben");
    }

    public String grund(String input) {
        String value = input.isBlank() ? defaultReason() : input;
        if (value.startsWith("@")) {
            value = settings().getString("reasons." + value.substring(1));
            if (value == null) throw new IllegalArgumentException("Diese Grundvorlage gibt es nicht.");
        }
        if (value.length() > 1024 || value.codePoints().anyMatch(Character::isISOControl)) throw new IllegalArgumentException("Ein Grund darf höchstens 1024 Zeichen und keine Steuerzeichen enthalten.");
        return value;
    }

    public <T> void speichern(org.bukkit.command.CommandSender sender, java.util.concurrent.Callable<T> operation, java.util.function.Consumer<T> danach) {
        auftraege.ausfuehren(operation).whenComplete((result, failure) -> {
            if (!isEnabled()) return;
            try { getServer().getScheduler().runTask(this, () -> {
                if (failure != null) {
                    var cause = failure instanceof java.util.concurrent.CompletionException && failure.getCause() != null ? failure.getCause() : failure;
                    getSLF4JLogger().warn("Voice-Änderung für {} nicht übernommen.", sender.getName(), cause);
                    sender.sendMessage(msg(cause instanceof java.util.concurrent.RejectedExecutionException ? "queue-full" : "save-failed"));
                } else danach.accept(result);
            }); } catch (org.bukkit.plugin.IllegalPluginAccessException stopping) { getSLF4JLogger().debug("Antwort während des Stopps verworfen.", stopping); }
        });
    }
    private void saeubern() {
        if (auftraege == null || !bereinigung.compareAndSet(false, true)) return;
        auftraege.ausfuehren(() -> { muteStore.purgeExpired(); banStore.purgeExpired(); return null; }).whenComplete((result, failure) -> {
            bereinigung.set(false);
            if (failure != null) getSLF4JLogger().warn("Abgelaufene Voice-Strafen konnten nicht bereinigt werden.", failure);
        });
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

    public synchronized void remember(UUID id, String name) {
        if (id == null || name == null) {
            return;
        }
        if (!name.equals(nameCache.get(id))) {
            Map<UUID, String> pending = new HashMap<>(nameCache);
            pending.put(id, name);
            if (saveNameCache(pending)) {
                nameCache = Map.copyOf(pending);
            }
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

    private synchronized void loadNameCache() {
        namesFile = new File(getDataFolder(), "names.yml");
        if (!namesFile.exists()) {
            return;
        }
        YamlConfiguration cfg = YamlDateien.laden(namesFile);
        Map<UUID, String> loaded = new HashMap<>();
        for (String key : cfg.getKeys(false)) {
            try {
                UUID id = UUID.fromString(key);
                if (!id.toString().equalsIgnoreCase(key) || !cfg.isString(key) || cfg.getString(key).isBlank()) {
                    throw new IllegalArgumentException("Ungültiger Namenseintrag: " + key);
                }
                loaded.put(id, cfg.getString(key));
            } catch (IllegalArgumentException failure) {
                throw new IllegalStateException("names.yml enthält einen ungültigen Eintrag: " + key + ". Die Datei bleibt erhalten.", failure);
            }
        }
        nameCache = Map.copyOf(loaded);
    }

    private boolean saveNameCache(Map<UUID, String> pending) {
        if (namesFile == null) {
            namesFile = new File(getDataFolder(), "names.yml");
        }
        YamlConfiguration cfg = new YamlConfiguration();
        for (Map.Entry<UUID, String> e : pending.entrySet()) {
            cfg.set(e.getKey().toString(), e.getValue());
        }
        try {
            YamlDateien.speichern(cfg, namesFile);
            return true;
        } catch (IOException e) {
            getSLF4JLogger().warn("names.yml konnte nicht gespeichert werden. Der bisherige Namenscache bleibt erhalten.", e);
            return false;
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
                        : de.lightrixx.advancedsvc.util.DurationFormat.formatUntil(ban.expiresAt());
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
