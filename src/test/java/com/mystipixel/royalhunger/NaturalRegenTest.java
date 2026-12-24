package com.mystipixel.royalhunger;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NaturalRegenTest {

    @Test
    void parsesNamesCaseInsensitively() {
        assertEquals(NaturalRegen.VANILLA, NaturalRegen.parse("vanilla"));
        assertEquals(NaturalRegen.SLOW, NaturalRegen.parse(" Slow "));
        assertEquals(NaturalRegen.OFF, NaturalRegen.parse("OFF"));
        assertNull(NaturalRegen.parse("fast"));
        assertNull(NaturalRegen.parse(""));
        assertNull(NaturalRegen.parse(null));
    }

    @Test
    void slowLimiterAllowsOneHealPerInterval() {
        NaturalRegen.Limiter limiter = new NaturalRegen.Limiter();
        UUID a = UUID.randomUUID();
        assertTrue(limiter.tryHeal(a, 100));
        assertFalse(limiter.tryHeal(a, 110));
        assertFalse(limiter.tryHeal(a, 100 + NaturalRegen.SLOW_INTERVAL_TICKS - 1));
        assertTrue(limiter.tryHeal(a, 100 + NaturalRegen.SLOW_INTERVAL_TICKS));
    }

    @Test
    void playersAreLimitedSeparatelyAndForgotten() {
        NaturalRegen.Limiter limiter = new NaturalRegen.Limiter();
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        assertTrue(limiter.tryHeal(a, 0));
        assertTrue(limiter.tryHeal(b, 1));
        limiter.forget(a);
        assertEquals(1, limiter.size());
        assertTrue(limiter.tryHeal(a, 2));
    }
}
