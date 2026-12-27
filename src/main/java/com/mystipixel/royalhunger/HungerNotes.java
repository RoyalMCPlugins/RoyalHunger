package com.mystipixel.royalhunger;

import com.mystipixel.royalcommon.profile.Skyblock;

import java.util.UUID;
import java.util.logging.Logger;

/**
 * Where a player's remembered hunger is kept. With RoyalSkyblock every profile has its own hunger, so it is a
 * note of the active profile, saved in the same row as that profile's food. Without it, it is on the player.
 */
final class HungerNotes {

    static final String KEY = "royalhunger:saved_hunger";

    /** The value kept on the player themselves; null for none. */
    interface OnPlayer {
        String get();

        void set(String text);
    }

    private final Skyblock skyblock;
    private final Logger logger;
    private boolean toldTooOld;

    HungerNotes(Skyblock skyblock, Logger logger) {
        this.skyblock = skyblock;
        this.logger = logger;
    }

    /** Null when nothing is remembered, or when it isn't known whose hunger this would be. */
    String get(UUID player, OnPlayer own) {
        return switch (skyblock.state()) {
            case ABSENT -> own.get();
            case RUNNING -> ofProfile(player, own);
            case TOO_OLD, OFF -> null;
        };
    }

    /** Null forgets it. Nothing is kept while it isn't known which profile it belongs to. */
    void set(UUID player, OnPlayer own, String text) {
        switch (skyblock.state()) {
            case ABSENT -> own.set(text);
            case RUNNING -> {
                if (skyblock.setNote(player, KEY, text)) {
                    own.set(null);
                }
            }
            case TOO_OLD -> {
                if (text != null) {    // only restore-on-leave asks to remember something
                    tellTooOld();
                }
            }
            case OFF -> { }
        }
    }

    private String ofProfile(UUID player, OnPlayer own) {
        String note = skyblock.note(player, KEY);
        if (note == null) {
            return null;    // no profile loaded
        }
        String old = own.get();
        if (old == null) {
            return note.isBlank() ? null : note;
        }
        // from before RoyalSkyblock was there or this was kept per profile: it goes to the first profile loaded
        if (note.isBlank()) {
            if (!skyblock.setNote(player, KEY, old)) {
                return null;
            }
            note = old;
        }
        own.set(null);
        return note;
    }

    private void tellTooOld() {
        if (!toldTooOld) {
            toldTooOld = true;
            logger.warning("restore-on-leave does nothing with this RoyalSkyblock, which is too old to keep a "
                    + "player's hunger with their profile. Update RoyalSkyblock.");
        }
    }
}
