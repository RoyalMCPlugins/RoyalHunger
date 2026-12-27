package com.mystipixel.royalhunger;

import com.mystipixel.royalcommon.profile.Skyblock.State;
import com.mystipixel.royalcommon.profile.testing.PretendSkyblock;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class HungerNotesTest {

    private static final String LOW = "4;0.0;1.0";
    private static final String HIGH = "15;2.0;0.0";

    private static final class Own implements HungerNotes.OnPlayer {
        String text;

        @Override
        public String get() {
            return text;
        }

        @Override
        public void set(String text) {
            this.text = text;
        }
    }

    private final UUID player = UUID.randomUUID();
    private final Own own = new Own();
    private final List<UUID> loaded = new ArrayList<>();
    private final List<String> warnings = new ArrayList<>();

    private HungerNotes notes(PretendSkyblock skyblock) {
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        logger.addHandler(new Handler() {
            @Override
            public void publish(LogRecord record) {
                warnings.add(record.getMessage());
            }

            @Override
            public void flush() { }

            @Override
            public void close() { }
        });
        skyblock.listen(new ProfileSwitches(loaded::add));
        return new HungerNotes(skyblock, logger);
    }

    @Test
    void staysOnThePlayerWithoutSkyblock() {
        HungerNotes notes = notes(new PretendSkyblock(State.ABSENT));
        notes.set(player, own, LOW);
        assertEquals(LOW, own.text);
        assertEquals(LOW, notes.get(player, own));
        notes.set(player, own, null);
        assertNull(own.text);
        assertNull(notes.get(player, own));
    }

    @Test
    void everyProfileHasItsOwn() {
        PretendSkyblock skyblock = new PretendSkyblock();
        UUID first = skyblock.create(player, "solo");
        UUID second = skyblock.create(player, "ironman");
        HungerNotes notes = notes(skyblock);
        skyblock.join(player, first);
        notes.set(player, own, LOW);
        skyblock.switchTo(player, second);
        assertNull(notes.get(player, own));
        notes.set(player, own, HIGH);
        skyblock.switchTo(player, first);
        assertEquals(LOW, notes.get(player, own));
        notes.set(player, own, null);
        assertNull(notes.get(player, own));
        skyblock.switchTo(player, second);
        assertEquals(HIGH, notes.get(player, own));
        assertNull(own.text);
        assertEquals(List.of(player, player, player, player), loaded);
    }

    @Test
    void oldValueGoesToTheFirstProfileOnly() {
        PretendSkyblock skyblock = new PretendSkyblock();
        UUID first = skyblock.create(player, "solo");
        UUID second = skyblock.create(player, "solo");
        HungerNotes notes = notes(skyblock);
        own.text = LOW;
        assertNull(notes.get(player, own));
        assertEquals(LOW, own.text);
        skyblock.join(player, first);
        assertEquals(LOW, notes.get(player, own));
        assertNull(own.text);
        skyblock.switchTo(player, second);
        assertNull(notes.get(player, own));
    }

    @Test
    void aProfilesOwnValueBeatsAnOldOne() {
        PretendSkyblock skyblock = new PretendSkyblock();
        UUID first = skyblock.create(player, "solo");
        HungerNotes notes = notes(skyblock);
        skyblock.join(player, first);
        notes.set(player, own, HIGH);
        own.text = LOW;
        assertEquals(HIGH, notes.get(player, own));
        assertNull(own.text);
    }

    @Test
    void keepsNothingWhileTheProfileIsUnknown() {
        PretendSkyblock skyblock = new PretendSkyblock();
        HungerNotes notes = notes(skyblock);
        notes.set(player, own, LOW);
        assertNull(own.text);
        skyblock.setState(State.OFF);
        notes.set(player, own, LOW);
        assertNull(own.text);
        own.text = HIGH;
        assertNull(notes.get(player, own));
        assertEquals(0, warnings.size());
    }

    @Test
    void saysOnceThatSkyblockIsTooOld() {
        HungerNotes notes = notes(new PretendSkyblock(State.TOO_OLD));
        assertNull(notes.get(player, own));
        notes.set(player, own, null);
        assertEquals(0, warnings.size());
        notes.set(player, own, LOW);
        notes.set(player, own, LOW);
        assertNull(own.text);
        assertEquals(1, warnings.size());
    }
}
