package com.mystipixel.royalhunger;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HungerSettingsTest {

    @Test
    void blacklistDisablesHungerEverywhereExceptListedWorlds() {
        HungerSettings s = HungerSettings.of("blacklist", true, List.of("world_hardcore"));
        assertTrue(s.hungerDisabledIn("world"));
        assertFalse(s.hungerDisabledIn("world_hardcore"));
    }

    @Test
    void emptyBlacklistDisablesHungerEverywhere() {
        HungerSettings s = HungerSettings.of("blacklist", true, List.of());
        assertTrue(s.hungerDisabledIn("world"));
        assertEquals("all worlds", s.describeScope());
    }

    @Test
    void whitelistDisablesHungerOnlyInListedWorlds() {
        HungerSettings s = HungerSettings.of("whitelist", true, List.of("hub"));
        assertTrue(s.hungerDisabledIn("hub"));
        assertFalse(s.hungerDisabledIn("world"));
    }

    @Test
    void emptyWhitelistDisablesHungerNowhere() {
        HungerSettings s = HungerSettings.of("whitelist", true, List.of());
        assertFalse(s.hungerDisabledIn("world"));
    }

    @Test
    void worldNamesMatchCaseInsensitivelyAndIgnoreSurroundingSpace() {
        HungerSettings s = HungerSettings.of("whitelist", true, List.of(" Hub "));
        assertTrue(s.hungerDisabledIn("HUB"));
        assertTrue(s.isListed("hub"));
    }

    @Test
    void blankAndNullEntriesAreIgnored() {
        HungerSettings s = HungerSettings.of("blacklist", true, Arrays.asList("", "  ", null, "world_nether"));
        assertEquals(1, s.listedCount());
    }

    @Test
    void duplicateEntriesAreCountedOnce() {
        HungerSettings s = HungerSettings.of("blacklist", true, List.of("hub", "HUB"));
        assertEquals(1, s.listedCount());
    }

    @Test
    void modeIsCaseInsensitiveAndUnknownModesFallBackToBlacklist() {
        assertTrue(HungerSettings.of("WhiteList", true, List.of()).whitelist());
        assertFalse(HungerSettings.of("whitelsit", true, List.of()).whitelist());
        assertFalse(HungerSettings.of(null, true, List.of()).whitelist());
        assertTrue(HungerSettings.isKnownMode(" Blacklist "));
        assertFalse(HungerSettings.isKnownMode("whitelsit"));
    }

    @Test
    void nullWorldNameNeverDisablesHunger() {
        assertFalse(HungerSettings.of("blacklist", true, List.of()).hungerDisabledIn(null));
    }

    @Test
    void fullSaturationIsCarriedThrough() {
        assertFalse(HungerSettings.of("blacklist", false, List.of()).global().fullSaturation());
    }

    @Test
    void allowEatingHoldsTheBarAt19OnlyWhileTryingToEat() {
        HungerSettings s = HungerSettings.of("blacklist", true, true, List.of());
        assertTrue(s.global().allowEating());
        assertEquals(19, s.global().pinnedFoodLevel(true));
        assertEquals(20, s.global().pinnedFoodLevel(false));
    }

    @Test
    void withEatingOffTheBarStaysAt20() {
        HungerSettings s = HungerSettings.of("blacklist", true, false, List.of());
        assertEquals(20, s.global().pinnedFoodLevel(true));
        assertEquals(20, s.global().pinnedFoodLevel(false));
    }

    @Test
    void eatingIsAllowedByDefault() {
        assertTrue(HungerSettings.of("blacklist", true, List.of()).global().allowEating());
    }

    // 19 must stay at or above vanilla's slow-regen threshold of 18
    @Test
    void edibleLevelKeepsVanillaRegenAndIsBelowFull() {
        assertTrue(HungerSettings.EDIBLE_FOOD >= 18);
        assertTrue(HungerSettings.EDIBLE_FOOD < HungerSettings.FULL_FOOD);
    }

    @Test
    void wildcardEntriesMatchWorldNames() {
        HungerSettings s = HungerSettings.of("whitelist", true, List.of("Garden_*", "*_nether", "a*b*c"));
        assertTrue(s.hungerDisabledIn("garden_1"));
        assertTrue(s.hungerDisabledIn("GARDEN_spawn"));
        assertTrue(s.hungerDisabledIn("garden_"));
        assertTrue(s.hungerDisabledIn("world_nether"));
        assertTrue(s.hungerDisabledIn("axxbyyc"));
        assertFalse(s.hungerDisabledIn("my_garden_1"));
        assertFalse(s.hungerDisabledIn("world_nether_old"));
        assertFalse(s.hungerDisabledIn("abd"));
        assertEquals(3, s.listedCount());
    }

    @Test
    void wildcardTreatsOtherCharactersLiterally() {
        HungerSettings s = HungerSettings.of("whitelist", true, List.of("w.rld*", "(x)?*"));
        assertTrue(s.hungerDisabledIn("w.rld_1"));
        assertFalse(s.hungerDisabledIn("world_1"));
        assertTrue(s.hungerDisabledIn("(x)?"));
        assertFalse(s.hungerDisabledIn("x"));
    }

    @Test
    void loneStarMatchesEveryWorld() {
        HungerSettings s = HungerSettings.of("blacklist", true, List.of("*"));
        assertFalse(s.hungerDisabledIn("world"));
        assertFalse(s.hungerDisabledIn("anything"));
    }

    @Test
    void duplicateWildcardsAreCountedOnce() {
        assertEquals(1, HungerSettings.of("blacklist", true, List.of("garden_*", "GARDEN_*")).listedCount());
    }

    @Test
    void lateRestoreSecondsStayWithinTheirLimits() {
        HungerSettings s = HungerSettings.of("blacklist", true, List.of());
        assertEquals(200, s.lateRestoreTicks());
        assertEquals(60, s.withLateRestoreSeconds(3).lateRestoreTicks());
        assertEquals(0, s.withLateRestoreSeconds(-5).lateRestoreTicks());
        assertEquals(6000, s.withLateRestoreSeconds(9999).lateRestoreTicks());
    }
}
