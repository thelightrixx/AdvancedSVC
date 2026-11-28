package de.lightrixx.vcextension.text;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import java.util.Map;
import java.util.regex.Pattern;

/** Formatiert Vorlagen. Namen und Gründe werden immer als Text eingesetzt. */
public final class Nachrichten {
    private static final Pattern PLACEHOLDERS = Pattern.compile("\\{([^{}]+)}");
    private Nachrichten() {
    }

    public static Component text(String value) {
        return text(value, Map.of());
    }

    public static Component text(String value, Map<String, String> placeholders) {
        Component formatted;
        if (value.indexOf((char) 0xa7) >= 0) {
            formatted = LegacyComponentSerializer.legacySection().deserialize(value);
        } else {
            formatted = MiniMessage.miniMessage().deserialize(value);
        }
        // Ein Durchlauf: Ein Name wie "{reason}" darf keinen zweiten Platzhalter auslösen.
        return formatted.replaceText(builder -> builder.match(PLACEHOLDERS).replacement((match, replacement) -> {
            String text = placeholders.get(match.group(1));
            return Component.text(text == null ? match.group() : text);
        }));
    }

    public static Component text(Component value) {
        return value;
    }
}
