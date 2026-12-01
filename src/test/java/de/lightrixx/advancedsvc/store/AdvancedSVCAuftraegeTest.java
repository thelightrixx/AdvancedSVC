package de.lightrixx.advancedsvc.store;

import org.junit.jupiter.api.Test;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

class AdvancedSVCAuftraegeTest {
    @Test void auftraegeBleibenGeordnetUndWerdenBeimSchliessenFertigGeschrieben() throws Exception {
        var queue = new AdvancedSVCAuftraege(); var start = new CountDownLatch(1); var release = new CountDownLatch(1);
        var first = queue.ausfuehren(() -> { start.countDown(); assertTrue(release.await(5, TimeUnit.SECONDS)); return 1; });
        assertTrue(start.await(5, TimeUnit.SECONDS)); var second = queue.ausfuehren(() -> { assertTrue(first.isDone()); return 2; });
        assertFalse(second.isDone()); release.countDown(); queue.close();
        assertEquals(1, first.get()); assertEquals(2, second.get());
        assertThrows(ExecutionException.class, () -> queue.ausfuehren(() -> 3).get());
    }
    @Test void fehlerSchliessenDenAuftragAbUndBlockierenNachfolgerNicht() throws Exception {
        try (var queue = new AdvancedSVCAuftraege()) {
            assertThrows(ExecutionException.class, () -> queue.ausfuehren(() -> { throw new AssertionError("Test"); }).get(5, TimeUnit.SECONDS));
            assertEquals(2, queue.ausfuehren(() -> 2).get(5, TimeUnit.SECONDS));
        }
    }
}
