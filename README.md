# VcExtension v1.2.1

VcExtension ergänzt Simple Voice Chat um Gruppenverwaltung, Mutes, Kicks und Bans. Voice-Strafen betreffen den Sprachchat; ein Voice-Kick entfernt den Spieler aus seiner Gruppe, ohne ihn vom Minecraft-Server zu trennen.

## Einrichten

| Server | Java | JAR-Endung |
|---|---|---|
| Paper/Purpur 1.21.8 | 21 | `paper-1.21.jar` |
| Paper/Purpur 26.1 | 25 | `paper.jar` |

Installiere genau eine JAR und die passende Serverversion von **Simple Voice Chat**. Die Teilnehmer brauchen weiterhin den Voicechat-Mod auf ihren Clients. Folia wird nicht unterstützt.

## Benutzen

```text
/vc-list
/vc-mute Alex everywhere 10m Test
/vc-status Alex
/vc-unmute Alex all
```

Die Befehle brauchen die jeweiligen `vc-extension.*`-Rechte. OPs haben die Verwaltungsrechte standardmäßig. Ein Mute gilt für eine Gruppe oder mit `everywhere` für den ganzen Sprachchat. Pro Spieler wird ein Mute gespeichert; ein anderer Bereich ersetzt den bisherigen.

`/vc-ban` sperrt Sprache und Gruppenbeitritte. Ohne Dauer gilt die Vorgabe aus `config.yml`; dauerhafte Bans brauchen zusätzlich `vc-extension.ban.perm`. Dagegen ist ein Mute ohne Dauer dauerhaft. Die [Befehlsreferenz](docs/index.html#/befehle) beschreibt die Syntax im Einzelnen.

Sichere `config.yml`, `mutes.yml`, `bans.yml` und `names.yml` im Ordner `plugins/VcExtension/`. `/vc-reload` prüft und lädt Konfiguration, Mutes und Bans. Neue JARs und Änderungen am Namenscache brauchen einen Neustart.

Mit `/vc-punishments all` siehst du aktive Mutes und Bans, mit `/vc-history Alex` die letzten Änderungen für einen Spieler. Jede Strafdatei behält höchstens 1000 Ereignisse; Strafe und Verlauf werden gemeinsam gespeichert. Erfolg wird erst nach der Speicherung gemeldet.

Für Gruppennamen mit Leerzeichen verwende etwa `/vc-mute Alex "Raid Team" 30m @spam`. Grundvorlagen stehen unter `reasons` in `config.yml`. `/vce help`, `version` und `diagnostics` ergänzen die bisherigen Einzelbefehle. Gruppen- und Straflisten haben Seiten.

Schreibänderungen werden vor dem Ersetzen gegen die Lesegrenze von 4 MiB je YAML-Datei geprüft. Eine zu große Änderung lässt den bisherigen Stand und seine Sicherung erhalten.

## Nachlesen

Im [Handbuch](https://thelightrixx.github.io/VcExtension/) stehen [erste Schritte](docs/index.html#/schnellstart), [Rechte](docs/index.html#/rechte), [Dauern](docs/index.html#/funktionsweise/dauern) und [Fehlerbehebung](docs/index.html#/fehlerbehebung). `docs/index.html` funktioniert auch offline.

## Download und eigener Build

Im [Release v1.2.1](https://github.com/thelightrixx/VcExtension/releases/tag/v1.2.1) findest du die JARs und `SHA256SUMS.txt`. Prüfe den Hash der gewählten Datei vor der Installation.

Zum Bauen brauchst du JDK 25 oder neuer und Python ab 3.10. Unter Windows führt `build_all_jars.bat nobump ci` alle Prüfungen aus und stellt die Ergebnisse in `dist/` bereit. Maven wird gefunden oder als Version 3.9.11 heruntergeladen. Die [Entwicklungsanleitung](docs/index.html#/projektstandard) beschreibt auch den Build unter Linux und macOS. Ein Build erhöht keine Versionsnummer.

## Lizenz

Plugin und Quellcode: [MIT](LICENSE). Die Lizenzhinweise der Handbuchschriften liegen unter [docs/licenses/](docs/licenses/).
