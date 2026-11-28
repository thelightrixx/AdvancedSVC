package de.lightrixx.vcextension.voice;

import de.lightrixx.vcextension.store.BanStore;
import de.lightrixx.vcextension.store.MuteStore;
import de.maxhenkel.voicechat.api.Group;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.JoinGroupEvent;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartedEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStoppedEvent;
import org.bukkit.plugin.java.JavaPlugin;

import org.jetbrains.annotations.Nullable;
import java.util.Collection;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Hält die Voicechat-Server-API und setzt Mute/Ban serverseitig durch.
 *
 * <p>Simple Voice Chat bietet keinen nativen Mute/Ban. Daher:
 * <ul>
 *   <li>Mute/Ban → {@link MicrophonePacketEvent#cancel()} blockiert Proximity- und Gruppen-Sprache.</li>
 *   <li>Ban → zusätzlich {@link JoinGroupEvent#cancel()} + sofortiges Entfernen aus der Gruppe.</li>
 * </ul>
 */
public final class VoiceManager {

    private final JavaPlugin plugin;
    private final MuteStore muteStore;
    private final BanStore banStore;
    private final AtomicReference<VoicechatServerApi> api = new AtomicReference<>();
    private Consumer<String> logInfo = s -> {};
    private Runnable onReady = () -> {};

    public VoiceManager(JavaPlugin plugin, MuteStore muteStore, BanStore banStore) {
        this.plugin = plugin;
        this.muteStore = muteStore;
        this.banStore = banStore;
    }

    public void setLogger(Consumer<String> logInfo) {
        this.logInfo = logInfo;
    }

    public void setOnReady(Runnable onReady) {
        this.onReady = onReady;
    }

    @Nullable
    public VoicechatServerApi api() {
        return api.get();
    }

    public boolean ready() {
        return api.get() != null;
    }

    public VoicechatPlugin createPlugin() {
        return new InnerPlugin();
    }

    public void clear() {
        api.set(null);
    }

    // ---------- Gruppen-Helfer ----------

    @Nullable
    public Group findGroup(String name) {
        VoicechatServerApi a = api.get();
        if (a == null || name == null) {
            return null;
        }
        String norm = name.trim();
        Collection<Group> groups = a.getGroups();
        for (Group g : groups) {
            if (g.getName().equalsIgnoreCase(norm)) {
                return g;
            }
        }
        // Fallback: enthält-Suche für Bequemlichkeit (erst exakter Treffer oben)
        for (Group g : groups) {
            if (g.getName().toLowerCase(java.util.Locale.ROOT).contains(norm.toLowerCase(java.util.Locale.ROOT))) {
                return g;
            }
        }
        return null;
    }

    @Nullable
    public String currentGroupName(UUID player) {
        VoicechatServerApi a = api.get();
        if (a == null) {
            return null;
        }
        VoicechatConnection con = a.getConnectionOf(player);
        if (con == null) {
            return null;
        }
        Group g = con.getGroup();
        return g == null ? null : g.getName();
    }

    public boolean joinGroup(UUID player, Group group) {
        VoicechatServerApi a = api.get();
        if (a == null) {
            return false;
        }
        VoicechatConnection con = a.getConnectionOf(player);
        if (con == null) {
            return false;
        }
        try {
            con.setGroup(group);
            return true;
        } catch (Exception e) {
            plugin.getSLF4JLogger().warn("setGroup fehlgeschlagen: " + e.getMessage());
            return false;
        }
    }

    public boolean leaveGroup(UUID player) {
        return joinGroup(player, null);
    }

    // ---------- Durchsetzung ----------

    private boolean isMutedFor(UUID player, @Nullable String groupName) {
        MuteStore.MuteEntry entry = muteStore.get(player);
        if (entry == null) {
            return false;
        }
        if (MuteStore.isEverywhere(entry.scope())) {
            return true;
        }
        if (groupName == null) {
            return false; // Gruppen-Mute blockiert Proximity nicht
        }
        return entry.scope().equalsIgnoreCase(groupName.trim());
    }

    private final class InnerPlugin implements VoicechatPlugin {

        @Override
        public String getPluginId() {
            return "vcextension";
        }

        @Override
        public void initialize(de.maxhenkel.voicechat.api.VoicechatApi voicechatApi) {
            logInfo.accept("Voicechat-API initialisiert.");
        }

        @Override
        public void registerEvents(EventRegistration registration) {
            registration.registerEvent(VoicechatServerStartedEvent.class, this::onServerStarted);
            registration.registerEvent(VoicechatServerStoppedEvent.class, e -> api.set(null));
            // Hohe Priorität, damit Mute/Ban vor anderen Plugins greift.
            registration.registerEvent(MicrophonePacketEvent.class, this::onMicrophone, 100);
            registration.registerEvent(JoinGroupEvent.class, this::onJoinGroup, 100);
        }

        private void onServerStarted(VoicechatServerStartedEvent event) {
            api.set(event.getVoicechat());
            logInfo.accept("Mit Simple Voice Chat verbunden (" + event.getVoicechat().getGroups().size() + " Gruppen aktiv).");
            onReady.run();
        }

        private void onMicrophone(MicrophonePacketEvent event) {
            if (event.isCancelled()) {
                return;
            }
            if (event.getSenderConnection() == null) {
                return;
            }
            UUID sender = event.getSenderConnection().getPlayer().getUuid();
            // 1) Ban blockiert alles
            if (banStore.isBanned(sender)) {
                event.cancel();
                return;
            }
            // 2) Mute prüfen (everywhere oder passende Gruppe)
            MuteStore.MuteEntry entry = muteStore.get(sender);
            if (entry == null) {
                return;
            }
            if (MuteStore.isEverywhere(entry.scope())) {
                event.cancel();
                return;
            }
            // Gruppen-Mute: aktuelle Gruppe des Senders vergleichen
            try {
                de.maxhenkel.voicechat.api.Group g = event.getSenderConnection().getGroup();
                String current = g == null ? null : g.getName();
                if (current != null && entry.scope().equalsIgnoreCase(current.trim())) {
                    event.cancel();
                } else if (current != null && entry.scope().equalsIgnoreCase(current.trim().toLowerCase(java.util.Locale.ROOT))) {
                    event.cancel();
                }
            } catch (Exception failure) {
                plugin.getSLF4JLogger().warn("Voice-Gruppenprüfung fehlgeschlagen; Sprachpaket vorsorglich blockiert.", failure);
                event.cancel();
            }
        }

        private void onJoinGroup(JoinGroupEvent event) {
            if (event.isCancelled()) {
                return;
            }
            UUID player = event.getConnection().getPlayer().getUuid();
            if (banStore.isBanned(player)) {
                event.cancel();
            }
        }
    }
}
