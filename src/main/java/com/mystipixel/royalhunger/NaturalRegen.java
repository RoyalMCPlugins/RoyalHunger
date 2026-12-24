package com.mystipixel.royalhunger;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * How much the full food bar heals where hunger is disabled. Servers whose health regeneration comes
 * from stats (EcoSkills and similar) often want the pinned bar to add little or nothing on top.
 * Bukkit-free so the timing can be tested.
 */
enum NaturalRegen {
    /** vanilla healing from the food bar, fast while saturation lasts */
    VANILLA,
    /** at most 1 HP every {@link #SLOW_INTERVAL_TICKS}, vanilla's rate for a bar of 18 or more without saturation */
    SLOW,
    /** no healing from the food bar at all; potions, beacons, stats and other plugins still heal */
    OFF;

    static final long SLOW_INTERVAL_TICKS = 80L;

    /** Unknown text gives null, so the caller can warn and fall back. */
    static NaturalRegen parse(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        if (value.trim().equalsIgnoreCase("false")) {
            return OFF; // YAML reads an unquoted off as the boolean false
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    String configName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Spaces out food-bar heals in {@link #SLOW} mode, per player. */
    static final class Limiter {

        private final Map<UUID, Long> lastHeal = new HashMap<>();

        /** True when a heal may go ahead now, and records it. */
        boolean tryHeal(UUID player, long tick) {
            Long last = lastHeal.get(player);
            if (last != null && tick - last < SLOW_INTERVAL_TICKS) {
                return false;
            }
            lastHeal.put(player, tick);
            return true;
        }

        void forget(UUID player) {
            lastHeal.remove(player);
        }

        void clear() {
            lastHeal.clear();
        }

        int size() {
            return lastHeal.size();
        }
    }
}
