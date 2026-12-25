package com.mystipixel.royalhunger;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JoinWindowTest {

    private final JoinWindow window = new JoinWindow();
    private final UUID player = UUID.randomUUID();

    @Test
    void isGoodForOneCorrectionPerJoin() {
        window.open(player, 100, 200);
        assertTrue(window.use(player, 300));
        assertFalse(window.use(player, 300));
        window.open(player, 1000, 200);
        assertTrue(window.use(player, 1001));
    }

    @Test
    void closesAfterItsTime() {
        window.open(player, 100, 200);
        assertFalse(window.use(player, 301));
    }

    @Test
    void neverOpensForSomeoneWhoDidNotJoinOrWhenSwitchedOff() {
        assertFalse(window.use(player, 5));
        window.open(player, 100, 0);
        assertFalse(window.use(player, 100));
    }

    @Test
    void pruneKeepsOnlyOpenWindows() {
        window.open(player, 100, 200);
        window.open(UUID.randomUUID(), 0, 50);
        window.prune(100);
        assertEquals(1, window.size());
        window.close(player);
        assertEquals(0, window.size());
    }
}
