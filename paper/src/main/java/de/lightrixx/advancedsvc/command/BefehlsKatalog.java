package de.lightrixx.advancedsvc.command;

import java.util.List;

/** Aus scripts/project.json erzeugt; mit sync-standard.py aktualisieren. */
public final class BefehlsKatalog {
    private BefehlsKatalog() { }
    public static final String WURZEL = "advancedsvc";
    public static final List<FamilienBefehle.Eintrag> EINTRAEGE = List.of(
            new FamilienBefehle.Eintrag("help", "help [Seite]", List.of("advancedsvc.help"), List.of(), false, 0, 1, List.of("help"), List.of("hilfe")),
            new FamilienBefehle.Eintrag("version", "version", List.of("advancedsvc.version"), List.of(), false, 0, 0, List.of("version"), List.of()),
            new FamilienBefehle.Eintrag("adminjoin", "adminjoin <Gruppe>", List.of("advancedsvc.adminjoin"), List.of(), true, 1, 9999, List.of("adminjoin"), List.of()),
            new FamilienBefehle.Eintrag("mute", "mute <Spieler> <Gruppe|everywhere> [Dauer] [Grund]", List.of("advancedsvc.mute"), List.of(), false, 2, 9999, List.of("mute"), List.of()),
            new FamilienBefehle.Eintrag("unmute", "unmute <Spieler> [Gruppe|everywhere|all]", List.of("advancedsvc.unmute"), List.of(), false, 1, 9999, List.of("unmute"), List.of()),
            new FamilienBefehle.Eintrag("kick", "kick <Spieler> [Grund]", List.of("advancedsvc.kick"), List.of(), false, 1, 9999, List.of("kick"), List.of()),
            new FamilienBefehle.Eintrag("ban", "ban <Spieler> [Dauer|perm] [Grund]", List.of("advancedsvc.ban"), List.of(), false, 1, 9999, List.of("ban"), List.of()),
            new FamilienBefehle.Eintrag("unban", "unban <Spieler>", List.of("advancedsvc.unban"), List.of(), false, 1, 1, List.of("unban"), List.of()),
            new FamilienBefehle.Eintrag("list", "list [Seite]", List.of("advancedsvc.list"), List.of(), false, 0, 1, List.of("list"), List.of()),
            new FamilienBefehle.Eintrag("status", "status [Spieler]", List.of("advancedsvc.status"), List.of(), false, 0, 1, List.of("status"), List.of()),
            new FamilienBefehle.Eintrag("punishments", "punishments [all|mute|ban] [Seite]", List.of("advancedsvc.punishments"), List.of(), false, 0, 2, List.of("punishments"), List.of()),
            new FamilienBefehle.Eintrag("history", "history <Spieler|UUID> [Seite]", List.of("advancedsvc.history"), List.of(), false, 1, 2, List.of("history"), List.of()),
            new FamilienBefehle.Eintrag("reload", "reload", List.of("advancedsvc.reload"), List.of(), false, 0, 0, List.of("reload"), List.of()),
            new FamilienBefehle.Eintrag("diagnostics", "diagnostics", List.of("advancedsvc.diagnostics"), List.of(), false, 0, 0, List.of("diagnostics"), List.of()),
            new FamilienBefehle.Eintrag("update", "update [status|check|apply confirm]", List.of("advancedsvc.update"), List.of(), false, 0, 2, List.of("update"), List.of()));
}
