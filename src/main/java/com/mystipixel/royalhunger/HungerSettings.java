package com.mystipixel.royalhunger;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

// Immutable, Bukkit-free snapshot; swapped whole on reload so bStats never sees a partial set.
final class HungerSettings {

    static final int FULL_FOOD = 20;
    // the client only starts eating a food without can_always_eat below 20, and 19 still allows slow regen
    static final int EDIBLE_FOOD = 19;
    static final int DEFAULT_LATE_RESTORE_SECONDS = 10;
    static final int MAX_LATE_RESTORE_SECONDS = 300;

    /**
     * What applies in one world.
     *
     * @param fullSaturation also hold saturation (fast regen)
     * @param allowEating    drop to 19 while a player tries to eat, so the food can be eaten
     * @param naturalRegen   healing from the pinned bar
     */
    record Rules(boolean fullSaturation, boolean allowEating, NaturalRegen naturalRegen) {

        /** The food level to hold a player at where hunger is disabled. */
        int pinnedFoodLevel(boolean tryingToEat) {
            return allowEating && tryingToEat ? EDIBLE_FOOD : FULL_FOOD;
        }
    }

    private final boolean whitelist;
    private final WorldList worlds;
    private final Rules global;
    private final List<WorldRule> worldRules;
    private final Set<String> eatingBlacklist; // lower-cased material keys, without the minecraft: namespace
    private final boolean restoreOnLeave;
    private final boolean bypassPermission;
    private final int lateRestoreSeconds;

    private HungerSettings(boolean whitelist, WorldList worlds, Rules global, List<WorldRule> worldRules,
                           Set<String> eatingBlacklist, boolean restoreOnLeave, boolean bypassPermission,
                           int lateRestoreSeconds) {
        this.whitelist = whitelist;
        this.worlds = worlds;
        this.global = global;
        this.worldRules = List.copyOf(worldRules);
        this.eatingBlacklist = Set.copyOf(eatingBlacklist);
        this.restoreOnLeave = restoreOnLeave;
        this.bypassPermission = bypassPermission;
        this.lateRestoreSeconds = lateRestoreSeconds;
    }

    static HungerSettings of(String mode, boolean fullSaturation, Collection<String> worldNames) {
        return of(mode, fullSaturation, true, worldNames);
    }

    static HungerSettings of(String mode, boolean fullSaturation, boolean allowEating, Collection<String> worldNames) {
        return of(mode, fullSaturation, allowEating, worldNames, List.of());
    }

    // anything other than "whitelist" (case-insensitive) is blacklist, the safe default
    static HungerSettings of(String mode, boolean fullSaturation, boolean allowEating, Collection<String> worldNames,
                             Collection<String> eatingBlacklist) {
        Set<String> noEating = new HashSet<>();
        for (String m : eatingBlacklist) {
            String key = materialKey(m);
            if (key != null) {
                noEating.add(key);
            }
        }
        return new HungerSettings(isWhitelist(mode), WorldList.of(worldNames),
                new Rules(fullSaturation, allowEating, NaturalRegen.VANILLA), List.of(), noEating, false, false,
                DEFAULT_LATE_RESTORE_SECONDS);
    }

    /** A copy with another natural-regen mode; null keeps vanilla. */
    HungerSettings withNaturalRegen(NaturalRegen mode) {
        Rules rules = new Rules(global.fullSaturation(), global.allowEating(), mode == null ? NaturalRegen.VANILLA : mode);
        return new HungerSettings(whitelist, worlds, rules, worldRules, eatingBlacklist, restoreOnLeave, bypassPermission,
                lateRestoreSeconds);
    }

    HungerSettings withWorldRules(List<WorldRule> rules) {
        return new HungerSettings(whitelist, worlds, global, rules, eatingBlacklist, restoreOnLeave, bypassPermission,
                lateRestoreSeconds);
    }

    HungerSettings withRestoreOnLeave(boolean restore) {
        return new HungerSettings(whitelist, worlds, global, worldRules, eatingBlacklist, restore, bypassPermission,
                lateRestoreSeconds);
    }

    HungerSettings withBypassPermission(boolean bypass) {
        return new HungerSettings(whitelist, worlds, global, worldRules, eatingBlacklist, restoreOnLeave, bypass,
                lateRestoreSeconds);
    }

    /** Zero or less switches the late correction off. */
    HungerSettings withLateRestoreSeconds(int seconds) {
        return new HungerSettings(whitelist, worlds, global, worldRules, eatingBlacklist, restoreOnLeave,
                bypassPermission, Math.clamp(seconds, 0, MAX_LATE_RESTORE_SECONDS));
    }

    /** "minecraft:Sweet_Berries " and "SWEET_BERRIES" both become "sweet_berries"; blank gives null. */
    static String materialKey(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        String key = name.trim().toLowerCase(Locale.ROOT);
        return key.startsWith("minecraft:") ? key.substring("minecraft:".length()) : key;
    }

    static boolean isWhitelist(String mode) {
        return mode != null && mode.trim().equalsIgnoreCase("whitelist");
    }

    static boolean isKnownMode(String mode) {
        return mode != null && (mode.trim().equalsIgnoreCase("whitelist") || mode.trim().equalsIgnoreCase("blacklist"));
    }

    boolean whitelist() {
        return whitelist;
    }

    String modeName() {
        return whitelist ? "whitelist" : "blacklist";
    }

    /** The values outside {@code world-rules}. */
    Rules global() {
        return global;
    }

    /** The values in this world: for each setting, the first rule that lists the world and sets it wins. */
    Rules rulesIn(String worldName) {
        Boolean saturation = null;
        Boolean eating = null;
        NaturalRegen regen = null;
        for (WorldRule rule : worldRules) {
            if (!rule.worlds().contains(worldName)) {
                continue;
            }
            saturation = saturation != null ? saturation : rule.fullSaturation();
            eating = eating != null ? eating : rule.allowEating();
            regen = regen != null ? regen : rule.naturalRegen();
        }
        if (saturation == null && eating == null && regen == null) {
            return global;
        }
        return new Rules(saturation != null ? saturation : global.fullSaturation(),
                eating != null ? eating : global.allowEating(),
                regen != null ? regen : global.naturalRegen());
    }

    int worldRuleCount() {
        return worldRules.size();
    }

    boolean restoreOnLeave() {
        return restoreOnLeave;
    }

    /** How long after a join a low food level is still taken for a late restore. */
    long lateRestoreTicks() {
        return lateRestoreSeconds * 20L;
    }

    boolean bypassPermission() {
        return bypassPermission;
    }

    /** Whether a food of this material (its key, e.g. "carrot") is kept from opening the eating window. */
    boolean eatingBlacklisted(String materialKey) {
        return materialKey != null && eatingBlacklist.contains(materialKey);
    }

    Set<String> eatingBlacklist() {
        return eatingBlacklist;
    }

    /** Listed names without a *, lower-cased, from {@code worlds} and {@code world-rules}. */
    Set<String> exactWorldNames() {
        Set<String> names = new HashSet<>(worlds.exactNames());
        worldRules.forEach(rule -> names.addAll(rule.worlds().exactNames()));
        return names;
    }

    int listedCount() {
        return worlds.size();
    }

    boolean isListed(String worldName) {
        return worlds.contains(worldName);
    }

    boolean hungerDisabledIn(String worldName) {
        if (worldName == null) {
            return false;
        }
        return whitelist == isListed(worldName);
    }

    String describeScope() {
        if (whitelist) {
            return worlds.isEmpty() ? "no worlds (whitelist is empty)" : worlds.size() + " whitelisted world(s)";
        }
        return worlds.isEmpty() ? "all worlds" : "all worlds except " + worlds.size() + " blacklisted";
    }
}
