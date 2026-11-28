package de.lightrixx.vcextension.text;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

/** Neue Texte nutzen MiniMessage; vorhandene Konfigurationen bleiben lesbar. */
public final class Nachrichten {
    private Nachrichten() {
    }

    public static Component text(String value) {
        if (value.indexOf((char) 0xa7) >= 0) {
            return LegacyComponentSerializer.legacySection().deserialize(value);
        }
        return MiniMessage.miniMessage().deserialize(value);
    }

    public static Component text(Component value) {
        return value;
    }
}
