package com.mystipixel.royalhunger;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SavedHungerTest {

    @Test
    void readsBackWhatItWrote() {
        SavedHunger hunger = new SavedHunger(7, 1.25f, 3.5f);
        assertEquals(hunger, SavedHunger.decode(hunger.encode()));
    }

    @Test
    void refusesAnythingElse() {
        assertNull(SavedHunger.decode(null));
        assertNull(SavedHunger.decode(""));
        assertNull(SavedHunger.decode("7;1.0"));
        assertNull(SavedHunger.decode("21;1.0;0.0"));
        assertNull(SavedHunger.decode("7;NaN;0.0"));
        assertNull(SavedHunger.decode("seven;1.0;0.0"));
    }
}
