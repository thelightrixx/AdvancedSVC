package de.lightrixx.vcextension.util;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Kleine Format-Helfer für Dauern und Zeitpunkte (deutsch). */
public final class DurationFormat {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.systemDefault());

    private DurationFormat() {}

    public static String formatDuration(long millis) {
        if (millis <= 0) {
            return "0m";
        }
        Duration d = Duration.ofMillis(millis);
        long days = d.toDays();
        long hours = d.toHoursPart();
        long minutes = d.toMinutesPart();
        long seconds = d.toSecondsPart();
        if (days > 0) {
            if (hours > 0) {
                return days + "d " + hours + "h";
            }
            if (minutes > 0) {
                return days + "d " + minutes + "m";
            }
            return days + "d";
        }
        if (hours > 0) {
            return minutes > 0 ? hours + "h " + minutes + "m" : hours + "h";
        }
        if (minutes > 0) {
            return seconds > 0 && minutes < 5 ? minutes + "m " + seconds + "s" : minutes + "m";
        }
        return seconds + "s";
    }

    public static String formatUntil(long epochMillis) {
        if (epochMillis <= 0) {
            return "permanent";
        }
        return FORMATTER.format(Instant.ofEpochMilli(epochMillis));
    }
}
