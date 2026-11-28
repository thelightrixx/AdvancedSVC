# AdvancedSVC v1.2.1

AdvancedSVC ergänzt Simple Voice Chat um Gruppenverwaltung, Mutes, Kicks und Bans. Voice-Strafen betreffen den Sprachchat; ein Voice-Kick entfernt den Spieler aus seiner Gruppe, ohne ihn vom Minecraft-Server zu trennen.

Projekt, JARs und Datenordner heißen **AdvancedSVC**. Der kurze Einstieg lautet `/asvc`, die Einzelbefehle beginnen mit `/asvc-`, die Rechte mit `advancedsvc.`. Es gibt keine Aliase unter der bisherigen Bezeichnung.

## Einrichten

| Server | Java | JAR-Endung |
|---|---|---|
| Paper/Purpur 1.21.8 | 21 | `paper-1.21.jar` |
| Paper/Purpur 26.1 | 25 | `paper.jar` |

Installiere genau eine JAR und die passende Serverversion von **Simple Voice Chat**. Die Teilnehmer brauchen weiterhin den Voicechat-Mod auf ihren Clients. Folia wird nicht unterstützt.

## Benutzen

```text
/asvc-list
/asvc-mute Alex everywhere 10m Test
/asvc-status Alex
/asvc-unmute Alex all
```

Die Befehle brauchen die jeweiligen `advancedsvc.*`-Rechte. OPs haben die Verwaltungsrechte standardmäßig. Ein Mute gilt für eine Gruppe oder mit `everywhere` für den ganzen Sprachchat. Pro Spieler wird ein Mute gespeichert; ein anderer Bereich ersetzt den bisherigen.

`/asvc-ban` sperrt Sprache und Gruppenbeitritte. Ohne Dauer gilt die Vorgabe aus `config.yml`; dauerhafte Bans brauchen zusätzlich `advancedsvc.ban.perm`. Dagegen ist ein Mute ohne Dauer dauerhaft. Die [Befehlsreferenz](docs/index.html#/befehle) beschreibt die Syntax im Einzelnen.

Sichere `config.yml`, `mutes.yml`, `bans.yml` und `names.yml` im Ordner `plugins/AdvancedSVC/`. `/asvc-reload` prüft und lädt Konfiguration, Mutes und Bans. Neue JARs und Änderungen am Namenscache brauchen einen Neustart.

Mit `/asvc-punishments all` siehst du aktive Mutes und Bans, mit `/asvc-history Alex` die letzten Änderungen für einen Spieler. Jede Strafdatei behält höchstens 1000 Ereignisse; Strafe und Verlauf werden gemeinsam gespeichert. Erfolg wird erst nach der Speicherung gemeldet.

Für Gruppennamen mit Leerzeichen verwende etwa `/asvc-mute Alex "Raid Team" 30m @spam`. Grundvorlagen stehen unter `reasons` in `config.yml`. `/asvc help`, `version` und `diagnostics` ergänzen die bisherigen Einzelbefehle. Gruppen- und Straflisten haben Seiten.

Schreibänderungen werden vor dem Ersetzen gegen die Lesegrenze von 4 MiB je YAML-Datei geprüft. Eine zu große Änderung lässt den bisherigen Stand und seine Sicherung erhalten.

## Betrieb und Updates

`/asvc update check` prüft auf eine neue stabile Version; `status` zeigt den Stand. Mit `/asvc update apply confirm` wird die geprüfte JAR für den nächsten normalen Serverstart in Papers Update-Ordner gelegt. Die laufende JAR und die installierte Plattformvariante bleiben erhalten. Nötiges Recht: `advancedsvc.update` (Standard: OP).

Automatische Prüfungen und Update-Texte stehen in `config/updates.yml`. Diese Datei separat mit `/asvc update reload` neu laden. Der [Updateablauf im Handbuch](docs/index.html#/betrieb/plugin-updates) beschreibt Prüfung, Ordner und Fehlerfälle.

<!-- SHARED:readme-update-note -->
Lies vor einem Update den [Changelog](docs/index.html#/changelog). [Speicherung und Sicherungen](docs/index.html#/speicher) nennt die zusammengehörigen Daten; [Betrieb und Updates](docs/index.html#/betrieb) beschreibt Vorbereitung, Neustart und Wiederherstellung.
<!-- /SHARED:readme-update-note -->

## Nachlesen

Das [Online-Handbuch](https://thelightrixx.github.io/AdvancedSVC/) enthält dieselben Inhalte wie die lokale Datei.

<!-- SHARED:readme-help -->
Die lokale Datei [docs/index.html](docs/index.html) enthält Inhalte, Suche, Schriften und Beispiele. Sie funktioniert offline und lässt sich über den Browser drucken. Downloads und externe Referenzen brauchen eine Internetverbindung.

Direkt zu [Installation](docs/index.html#/installation), [Schnellstart](docs/index.html#/schnellstart), [Befehlen](docs/index.html#/befehle), [Berechtigungen](docs/index.html#/rechte), [Konfiguration](docs/index.html#/config-uebersicht), [Fehlerbehebung](docs/index.html#/fehlerbehebung) und [Entwicklung](docs/index.html#/projektstandard).
<!-- /SHARED:readme-help -->

## Download und eigener Build

Im [Release v1.2.1](https://github.com/thelightrixx/AdvancedSVC/releases/tag/v1.2.1) findest du die JARs und `SHA256SUMS.txt`. Prüfe den Hash der gewählten Datei vor der Installation.

<!-- SHARED:readme-build -->
Zum Bauen brauchst du JDK 25 oder neuer und Python ab 3.10. Unter Windows führt `build_all_jars.bat nobump ci` alle Prüfungen aus und stellt die Ergebnisse in `dist/` bereit. Maven wird gefunden oder als Version 3.9.11 heruntergeladen. Die [Entwicklungsanleitung](docs/index.html#/projektstandard) beschreibt auch den Build unter Linux und macOS. Ein Build erhöht keine Versionsnummer.
<!-- /SHARED:readme-build -->

## Lizenz

Plugin und Quellcode: [MIT](LICENSE). Die Lizenzhinweise der Handbuchschriften liegen unter [docs/licenses/](docs/licenses/). Die vollständigen Texte sind im [Handbuch](docs/index.html#/lizenz) auch offline enthalten.
