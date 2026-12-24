package com.mystipixel.royalhunger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

// Immutable, Bukkit-free snapshot; swapped whole on reload so bStats never sees a partial set.
final class HungerSettings {

    static final int FULL_FOOD = 20;
    // the client only starts eating a food without can_always_eat below 20, and 19 still allows slow regen
    static final int EDIBLE_FOOD = 19;

    private final boolean whitelist;
    private final boolean fullSaturation;   // also pin saturation (fast regen)
    private final boolean allowEating;      // drop to 19 while a player tries to eat, so the food can be eaten
    private final Set<String> worlds;       // lower-cased world names
    private final List<Pattern> patterns;   // entries containing *, as patterns
    private final Set<String> eatingBlacklist; // lower-cased material keys, without the minecraft: namespace
    private final NaturalRegen naturalRegen;   // healing from the pinned bar

    private HungerSettings(boolean whitelist, boolean fullSaturation, boolean allowEating, Set<String> worlds,
                           List<Pattern> patterns, Set<String> eatingBlacklist, NaturalRegen naturalRegen) {
        this.whitelist = whitelist;
        this.fullSaturation = fullSaturation;
        this.allowEating = allowEating;
        this.worlds = Set.copyOf(worlds);
        this.patterns = List.copyOf(patterns);
        this.eatingBlacklist = Set.copyOf(eatingBlacklist);
        this.naturalRegen = naturalRegen;
    }

    /** A copy with another natural-regen mode; null keeps vanilla. */
    HungerSettings withNaturalRegen(NaturalRegen mode) {
        return new HungerSettings(whitelist, fullSaturation, allowEating, worlds, patterns, eatingBlacklist,
                mode == null ? NaturalRegen.VANILLA : mode);
    }

    NaturalRegen naturalRegen() {
        return naturalRegen;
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
        Set<String> worlds = new HashSet<>();
        Set<String> globs = new HashSet<>();
        List<Pattern> patterns = new ArrayList<>();
        for (String w : worldNames) {
            if (w == null || w.isBlank()) {
                continue;
            }
            String name = w.trim().toLowerCase(Locale.ROOT);
            if (name.indexOf('*') < 0) {
                worlds.add(name);
            } else if (globs.add(name)) {
                patterns.add(glob(name));
            }
        }
        worlds.addAll(globs);
        Set<String> noEating = new HashSet<>();
        for (String m : eatingBlacklist) {
            String key = materialKey(m);
            if (key != null) {
                noEating.add(key);
            }
        }
        return new HungerSettings(isWhitelist(mode), fullSaturation, allowEating, worlds, patterns, noEating,
                NaturalRegen.VANILLA);
    }

    /** "minecraft:Sweet_Berries " and "SWEET_BERRIES" both become "sweet_berries"; blank gives null. */
    static String materialKey(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        String key = name.trim().toLowerCase(Locale.ROOT);
        return key.startsWith("minecraft:") ? key.substring("minecraft:".length()) : key;
    }

    // * matches any run of characters; everything else is literal
    private static Pattern glob(String name) {
        String[] parts = name.split("\\*", -1);
        StringBuilder regex = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                regex.append(".*");
            }
            if (!parts[i].isEmpty()) {
                regex.append(Pattern.quote(parts[i]));
            }
        }
        return Pattern.compile(regex.toString());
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

    boolean fullSaturation() {
        return fullSaturation;
    }

    boolean allowEating() {
        return allowEating;
    }

    /** Whether a food of this material (its key, e.g. "carrot") is kept from opening the eating window. */
    boolean eatingBlacklisted(String materialKey) {
        return materialKey != null && eatingBlacklist.contains(materialKey);
    }

    Set<String> eatingBlacklist() {
        return eatingBlacklist;
    }

    /** The food level to hold a player at where hunger is disabled. */
    int pinnedFoodLevel(boolean tryingToEat) {
        return allowEating && tryingToEat ? EDIBLE_FOOD : FULL_FOOD;
    }

    /** Listed names without a *, lower-cased. */
    List<String> exactWorldNames() {
        return worlds.stream().filter(w -> w.indexOf('*') < 0).toList();
    }

    int listedCount() {
        return worlds.size();
    }

    boolean isListed(String worldName) {
        if (worldName == null) {
            return false;
        }
        String name = worldName.toLowerCase(Locale.ROOT);
        if (worlds.contains(name)) {
            return true;
        }
        for (Pattern p : patterns) {
            if (p.matcher(name).matches()) {
                return true;
            }
        }
        return false;
    }

    boolean hungerDisabledIn(String worldName) {
        if (worldName == null) {
            return false;
        }
        boolean listed = isListed(worldName);
        return whitelist ? listed : !listed;
    }

    String describeScope() {
        if (whitelist) {
            return worlds.isEmpty() ? "no worlds (whitelist is empty)" : worlds.size() + " whitelisted world(s)";
        }
        return worlds.isEmpty() ? "all worlds" : "all worlds except " + worlds.size() + " blacklisted";
    }
}
