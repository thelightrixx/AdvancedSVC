package de.lightrixx.vcextension.util;

/** Gruppennamen mit Leerzeichen können vor Dauer und Grund in Anführungszeichen stehen. */
public record GruppenArgument(String name, int danach) {
    public static GruppenArgument lesen(String[] args, int start) {
        if (start >= args.length) throw new IllegalArgumentException("Gruppenname fehlt.");
        String first = args[start];
        if (!first.startsWith("\"")) return new GruppenArgument(pruefen(first), start + 1);
        var text = new StringBuilder(first.substring(1));
        int end = start + 1;
        while ((text.isEmpty() || text.charAt(text.length() - 1) != '"') && end < args.length) text.append(' ').append(args[end++]);
        if (text.isEmpty() || text.charAt(text.length() - 1) != '"') throw new IllegalArgumentException("Das schließende Anführungszeichen fehlt.");
        text.setLength(text.length() - 1);
        return new GruppenArgument(pruefen(text.toString()), end);
    }
    private static String pruefen(String name) {
        if (name.isBlank() || name.length() > 128 || name.indexOf('"') >= 0 || name.codePoints().anyMatch(Character::isISOControl)) throw new IllegalArgumentException("Ungültiger Gruppenname.");
        return name;
    }
    public static String vervollstaendigen(String name) { return name.contains(" ") ? '"' + name + '"' : name; }
}
