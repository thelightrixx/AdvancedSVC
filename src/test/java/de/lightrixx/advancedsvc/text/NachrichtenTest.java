package de.lightrixx.advancedsvc.text;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import java.util.Map;

class NachrichtenTest {
    @Test
    void liestNeueUndVorhandeneNachrichten() {
        var plain = PlainTextComponentSerializer.plainText();
        assertEquals("Test", plain.serialize(Nachrichten.text("<green>Test")));
        assertEquals("Test", plain.serialize(Nachrichten.text(Character.toString((char) 0xa7) + "aTest")));
    }

    @Test
    void behandeltPlatzhalterwerteAlsTextUndErsetztSieNurEinmal() {
        var result = Nachrichten.text("<yellow>{name}: {reason}",
                Map.of("name", "{reason}", "reason", "<click:run_command:'/op Test'><red>Text"));
        assertEquals("{reason}: <click:run_command:'/op Test'><red>Text",
                PlainTextComponentSerializer.plainText().serialize(result));
        assertNull(result.clickEvent());
        for (var child : result.children()) assertNull(child.clickEvent());
    }
}
