package com.mystipixel.royalhunger;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The moments after a join in which a low food level is taken for an inventory-sync plugin loading the
 * player's saved food late. Setting food fires no event, so that can't be told from a level set on purpose
 * except by when it happens. Good for one correction per join: a plugin that then sets a level again meant it.
 * Bukkit-free so the timing can be tested.
 */
final class JoinWindow {

    private final Map<UUID, Long> lastTick = new HashMap<>();

    /** Opens the window for a player who just joined; zero ticks or less leaves it closed. */
    void open(UUID player, long now, long ticks) {
        if (ticks > 0) {
            lastTick.put(player, now + ticks);
        }
    }

    /** Whether the player's window is open, closing it either way. */
    boolean use(UUID player, long now) {
        Long last = lastTick.remove(player);
        return last != null && now <= last;
    }

    void close(UUID player) {
        lastTick.remove(player);
    }

    void prune(long now) {
        lastTick.values().removeIf(last -> now > last);
    }

    int size() {
        return lastTick.size();
    }
}
