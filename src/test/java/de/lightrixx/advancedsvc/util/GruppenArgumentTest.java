package de.lightrixx.advancedsvc.util;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GruppenArgumentTest {
    @Test void einfacheUndZitierteNamenLassenDauerUndGrundUebrig() {
        assertEquals(new GruppenArgument("everywhere", 2), GruppenArgument.lesen(new String[]{"Alex", "everywhere", "30m"}, 1));
        assertEquals(new GruppenArgument("Raid Team", 3), GruppenArgument.lesen(new String[]{"Alex", "\"Raid", "Team\"", "30m", "Grund"}, 1));
        assertEquals(new GruppenArgument("Raid Team", 2), GruppenArgument.lesen(new String[]{"Alex", "\"Raid Team\"", "30m"}, 1));
    }
    @Test void offeneUndLeereAnfuehrungszeichenSindFehler() {
        for (String[] args : new String[][]{{"\"Raid", "Team"}, {"\"\""}, {"\""}, {""}}) assertThrows(IllegalArgumentException.class, () -> GruppenArgument.lesen(args, 0));
    }
}
