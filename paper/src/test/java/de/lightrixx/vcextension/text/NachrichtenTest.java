package de.lightrixx.vcextension.text;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NachrichtenTest {
    @Test
    void liestNeueUndVorhandeneNachrichten() {
        var plain = PlainTextComponentSerializer.plainText();
        assertEquals("Test", plain.serialize(Nachrichten.text("<green>Test")));
        assertEquals("Test", plain.serialize(Nachrichten.text(Character.toString((char) 0xa7) + "aTest")));
    }
}
