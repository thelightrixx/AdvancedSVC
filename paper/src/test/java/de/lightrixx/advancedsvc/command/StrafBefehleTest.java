package de.lightrixx.advancedsvc.command;

import de.lightrixx.advancedsvc.AdvancedSVCPlugin;
import de.lightrixx.advancedsvc.store.BanStore;
import de.lightrixx.advancedsvc.store.MuteStore;
import de.lightrixx.advancedsvc.util.TimeParser;
import de.lightrixx.advancedsvc.voice.VoiceManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class StrafBefehleTest {
    private AdvancedSVCPlugin plugin;
    private CommandSender sender;
    private BanStore bans;
    private MuteStore mutes;
    private YamlConfiguration config;
    private final UUID id = UUID.randomUUID();

    @BeforeEach
    void setup() {
        plugin = mock(AdvancedSVCPlugin.class);
        sender = mock(CommandSender.class);
        var player = mock(OfflinePlayer.class);
        when(player.getUniqueId()).thenReturn(id);
        when(player.getName()).thenReturn("Alex");
        when(plugin.resolve("Alex")).thenReturn(player);
        when(sender.getName()).thenReturn("Team");
        when(plugin.timeParser()).thenReturn(new TimeParser());
        bans = mock(BanStore.class);
        mutes = mock(MuteStore.class);
        when(plugin.bans()).thenReturn(bans);
        when(plugin.mutes()).thenReturn(mutes);
        when(plugin.voice()).thenReturn(mock(VoiceManager.class));
        when(plugin.msg(anyString(), anyMap())).thenReturn(Component.empty());
        config = new YamlConfiguration();
        config.set("default-ban-duration", "1h");
        config.set("max-ban-duration", "30d");
        when(plugin.settings()).thenReturn(config);
        when(plugin.defaultReason()).thenReturn("Kein Grund angegeben");
        when(plugin.grund(anyString())).thenCallRealMethod();
        doAnswer(call -> {
            var work = (java.util.concurrent.Callable<?>) call.getArgument(1);
            var success = (java.util.function.Consumer<Object>) call.getArgument(2);
            success.accept(work.call()); return null;
        }).when(plugin).speichern(any(), any(), any());
    }

    private void ban(String... args) {
        try (var bukkit = mockStatic(Bukkit.class)) {
            new BanCommand(plugin).onCommand(sender, mock(Command.class), "asvc-ban", args);
        }
    }

    @Test
    void dauerhafteBansBrauchenDasZusaetzlicheRecht() {
        ban("Alex", "perm");
        verify(bans, never()).banIfAbsent(any(), anyLong(), anyString(), anyString());
        when(sender.hasPermission("advancedsvc.ban.perm")).thenReturn(true);
        ban("Alex", "perm", "Spamming");
        verify(bans).banIfAbsent(id, 0, "Spamming", "Team");
    }

    @Test
    void dieVorgabedauerDarfDasMaximumNichtUmgehen() {
        config.set("default-ban-duration", "90d");
        ban("Alex");
        verify(bans, never()).banIfAbsent(any(), anyLong(), anyString(), anyString());
    }

    @Test
    void grundOhneDauerVerwendetDieVorgabe() {
        long before = System.currentTimeMillis();
        ban("Alex", "Spamming");
        verify(bans).banIfAbsent(eq(id), longThat(value -> value >= before + 3_600_000 && value <= System.currentTimeMillis() + 3_600_000), eq("Spamming"), eq("Team"));
    }

    @Test
    void ungueltigeNumerischeDauerWirdNichtZuEinemGrund() {
        ban("Alex", "0h");
        verify(bans, never()).banIfAbsent(any(), anyLong(), anyString(), anyString());
    }

    @Test
    void muteMitUeberlaufWirdNichtDauerhaft() {
        try (var bukkit = mockStatic(Bukkit.class)) {
            new MuteCommand(plugin).onCommand(sender, mock(Command.class), "asvc-mute",
                    new String[]{"Alex", "everywhere", "9223372036854775s"});
        }
        verify(mutes, never()).mute(any(), anyString(), anyLong(), anyString(), anyString());
    }

    @Test void grundvorlagenUndGruppenMitLeerzeichenWerdenRichtigAufgeloest() {
        config.set("reasons.spam", "Voice-Spam");
        var voice = plugin.voice();
        var api = mock(de.maxhenkel.voicechat.api.VoicechatServerApi.class);
        var group = mock(de.maxhenkel.voicechat.api.Group.class);
        when(group.getName()).thenReturn("Raid Team");
        when(voice.api()).thenReturn(api); when(voice.findGroup("Raid Team")).thenReturn(group);
        try (var bukkit = mockStatic(Bukkit.class)) {
            new MuteCommand(plugin).onCommand(sender, mock(Command.class), "asvc-mute", new String[]{"Alex", "\"Raid", "Team\"", "30m", "@spam"});
        }
        verify(mutes).mute(eq(id), eq("Raid Team"), longThat(t -> t > System.currentTimeMillis()), eq("Voice-Spam"), eq("Team"), isNull());
    }
}
