package de.lightrixx.advancedsvc.util;

import java.util.Locale;

/** Parst Dauern wie 30s, 10m, 2h, 7d, 1w, 1mo, 1y sowie perm/permanent. */
public final class TimeParser {

    public sealed interface Result permits Result.Duration, Result.Permanent, Result.Invalid {
        record Duration(long millis) implements Result {}
        record Permanent() implements Result {}
        record Invalid() implements Result {}
    }

    private static final long SECOND = 1000L;
    private static final long MINUTE = 60L * SECOND;
    private static final long HOUR = 60L * MINUTE;
    private static final long DAY = 24L * HOUR;
    private static final long WEEK = 7L * DAY;
    private static final long MONTH = 30L * DAY;
    private static final long YEAR = 365L * DAY;

    public Result parse(String input) {
        if (input == null) {
            return new Result.Invalid();
        }
        String norm = input.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
        if (norm.isEmpty()) {
            return new Result.Invalid();
        }
        if (norm.equals("perm") || norm.equals("permanent") || norm.equals("perma")) {
            return new Result.Permanent();
        }
        long total = 0L;
        int i = 0;
        int len = norm.length();
        while (i < len) {
            int numStart = i;
            while (i < len && Character.isDigit(norm.charAt(i))) {
                i++;
            }
            if (i == numStart) {
                return new Result.Invalid();
            }
            long value;
            try {
                value = Long.parseLong(norm.substring(numStart, i));
            } catch (NumberFormatException e) {
                return new Result.Invalid();
            }
            int sufStart = i;
            while (i < len && Character.isLetter(norm.charAt(i))) {
                i++;
            }
            String suffix = norm.substring(sufStart, i);
            long mult = multiplier(suffix);
            if (mult < 0) {
                return new Result.Invalid();
            }
            try {
                total = Math.addExact(total, Math.multiplyExact(value, mult));
            } catch (ArithmeticException e) {
                return new Result.Invalid();
            }
        }
        if (total <= 0) {
            return new Result.Invalid();
        }
        return new Result.Duration(total);
    }

    private long multiplier(String suffix) {
        return switch (suffix) {
            case "", "m" -> MINUTE;
            case "s" -> SECOND;
            case "h" -> HOUR;
            case "d" -> DAY;
            case "w" -> WEEK;
            case "mo" -> MONTH;
            case "y" -> YEAR;
            default -> -1L;
        };
    }

    public static long expiresAt(long now, long duration) {
        if (now < 0 || duration <= 0) {
            throw new IllegalArgumentException("Der Zeitpunkt und die Dauer müssen positiv sein.");
        }
        return Math.addExact(now, duration);
    }
}
