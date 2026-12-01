# AdvancedSVC v1.3.1

Kleines Experiment für **Paper/Purpur 26.1 mit Java 25**. Folia wird nicht unterstützt; neue Builds für 1.21 sind nicht vorgesehen. Frühere Releases bleiben verfügbar.

Gruppenverwaltung, Mutes und Bans für Simple Voice Chat. Benötigt das passende Simple-Voice-Chat-Serverplugin; Teilnehmer benötigen den zugehörigen Client-Mod.

`/advancedsvc list` zeigt Gruppen, `/advancedsvc mute Alex everywhere 10m Test` schaltet einen Spieler stumm. Einzelbefehle beginnen mit `/advancedsvc-`, Rechte mit `advancedsvc.`. `/advancedsvc help` zeigt Syntax und benötigte Rechte. Ein Voice-Kick entfernt eine Gruppenmitgliedschaft, ohne die Minecraft-Verbindung zu trennen.

Einstellungen stehen in `config.yml`, Texte in `messages.yml`. Gespeicherte Mutes und Bans bleiben erhalten; Änderungen werden erst nach erfolgreicher Speicherung aktiv.

## Installation und Befehle

Die JAR aus den [GitHub-Releases](https://github.com/thelightrixx/AdvancedSVC/releases/latest) in `plugins/` legen und den Server starten. Je Plugin nur eine JAR installieren. Bestehende Konfigurationen und Daten weiterverwenden.

`/advancedsvc help` zeigt die erlaubten Befehle, `version` die installierte Version, `reload` lädt Einstellungen und Texte und `diagnostics` hilft bei der Fehlersuche. Verwaltungsrechte: `advancedsvc.reload`, `advancedsvc.diagnostics` und `advancedsvc.update` (Standard: OP).

## Updates und Build

`/advancedsvc update check` prüft stabile GitHub-Releases, `update status` zeigt den Stand. `update apply confirm` lädt die geprüfte JAR in Papers Update-Ordner; übernommen wird sie beim nächsten normalen Serverstart. `config/updates.yml` steuert automatische Prüfungen und Texte. Die SHA-256-Prüfsummen bleiben Teil jedes Releases.

Mit JDK 25 oder neuer `build_all_jars.bat` starten. Maven wird gefunden oder bei Bedarf geprüft heruntergeladen; Python ist nicht erforderlich. Der Build führt alle Tests aus und legt JAR und `SHA256SUMS.txt` in `dist/` ab. `build_all_jars.bat nobump ci` bleibt gültig. Unter Linux/macOS: `mvn clean verify` (JAR in `target/`). Builds ändern keine Versionsnummer.

GitHub baut und testet Änderungen automatisch. Ein Tag im Format `vMajor.Minor.Patch`, passend zu `pom.xml`, veröffentlicht die JAR mit Prüfsumme. Die Projekte haben keine gemeinsame Quellcode-Vorlage.

Lizenz: [MIT](LICENSE).
