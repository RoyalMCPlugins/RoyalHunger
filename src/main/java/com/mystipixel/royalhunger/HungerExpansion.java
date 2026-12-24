package com.mystipixel.royalhunger;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/** {@code %royalhunger_disabled%}: true where the player's hunger is switched off, so a HUD can hide the food bar. */
final class HungerExpansion extends PlaceholderExpansion {

    private final RoyalHungerPlugin plugin;

    HungerExpansion(RoyalHungerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getIdentifier() {
        return "royalhunger";
    }

    @Override
    public String getAuthor() {
        return "Mystipixel";
    }

    @Override
    public String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer offline, String params) {
        if (!params.equalsIgnoreCase("disabled")) {
            return null;
        }
        Player player = offline == null ? null : offline.getPlayer();
        return player == null ? "" : String.valueOf(plugin.manages(player));
    }
}
