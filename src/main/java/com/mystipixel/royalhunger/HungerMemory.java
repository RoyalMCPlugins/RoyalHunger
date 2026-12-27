package com.mystipixel.royalhunger;

import com.mystipixel.royalcommon.profile.Skyblock;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Remembers a player's own hunger while they are where hunger is off, so visiting such a world isn't a free
 * meal. Kept in the player's persistent data, or with their RoyalSkyblock profile (see {@link HungerNotes}), so it
 * survives a relog or restart in between.
 */
final class HungerMemory {

    private final NamespacedKey key;
    private final HungerNotes notes;
    // died and not yet respawned: vanilla resets their hunger, so what they had at death must not be kept
    private final Set<UUID> dead = new HashSet<>();

    HungerMemory(Plugin plugin, Skyblock skyblock) {
        this.key = new NamespacedKey(plugin, "saved_hunger");
        this.notes = new HungerNotes(skyblock, plugin.getLogger());
    }

    /** On moving from a world with normal hunger to one without. */
    void remember(Player player) {
        store(player, dead.contains(player.getUniqueId()) ? SavedHunger.RESPAWNED
                : SavedHunger.of(player.getFoodLevel(), player.getSaturation(), player.getExhaustion()));
    }

    boolean remembers(Player player) {
        return notes.get(player.getUniqueId(), on(player)) != null;
    }

    /** On being somewhere with normal hunger: takes the saved values out, and applies them if asked to. */
    void recall(Player player, boolean apply) {
        String text = notes.get(player.getUniqueId(), on(player));
        if (text == null) {
            return;
        }
        notes.set(player.getUniqueId(), on(player), null);
        SavedHunger saved = SavedHunger.decode(text);
        if (apply && saved != null) {
            player.setFoodLevel(saved.food());
            player.setSaturation(saved.saturation());
            player.setExhaustion(saved.exhaustion());
        }
    }

    void died(Player player) {
        dead.add(player.getUniqueId());
        if (remembers(player)) {
            store(player, SavedHunger.RESPAWNED);
        }
    }

    void respawned(UUID player) {
        dead.remove(player);
    }

    private void store(Player player, SavedHunger saved) {
        notes.set(player.getUniqueId(), on(player), saved.encode());
    }

    private HungerNotes.OnPlayer on(Player player) {
        return new HungerNotes.OnPlayer() {
            @Override
            public String get() {
                return player.getPersistentDataContainer().get(key, PersistentDataType.STRING);
            }

            @Override
            public void set(String text) {
                if (text == null) {
                    player.getPersistentDataContainer().remove(key);
                } else {
                    player.getPersistentDataContainer().set(key, PersistentDataType.STRING, text);
                }
            }
        };
    }
}
