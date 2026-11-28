package de.lightrixx.advancedsvc.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TimeParserTest {
    private final TimeParser parser = new TimeParser();

    @Test
    void prueftZusammengesetzteDauerUndPermanenteStrafe() {
        assertEquals(new TimeParser.Result.Duration(5_400_000), parser.parse("1h 30m"));
        assertEquals(new TimeParser.Result.Duration(120_000), parser.parse("2"));
        assertInstanceOf(TimeParser.Result.Permanent.class, parser.parse("PERM"));
    }

    @Test
    void weistUeberlaufUndUngueltigeDauernAb() {
        for (String input : new String[]{"", "0s", "-1d", "1x", "99999999999999999999999y", "9223372036854775807d"}) {
            assertInstanceOf(TimeParser.Result.Invalid.class, parser.parse(input), input);
        }
        assertInstanceOf(TimeParser.Result.Invalid.class, parser.parse(null));
    }

    @Test
    void laesstDieAblaufzeitNichtInEinePermanenteStrafeUeberlaufen() {
        assertEquals(12_000, TimeParser.expiresAt(10_000, 2_000));
        assertThrows(ArithmeticException.class, () -> TimeParser.expiresAt(10_000, Long.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> TimeParser.expiresAt(10_000, 0));
    }
}
