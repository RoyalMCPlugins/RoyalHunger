package com.mystipixel.royalhunger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * One entry of {@code world-rules}: settings that differ in some worlds. A null setting is one the entry
 * doesn't mention, so a later entry or the global value decides it.
 */
record WorldRule(WorldList worlds, Boolean fullSaturation, Boolean allowEating, NaturalRegen naturalRegen) {

    private static final Set<String> KEYS = Set.of("worlds", "full-saturation", "allow-eating", "natural-regen");

    /** Reads the config's list of maps. What can't be read is reported to {@code problems} and left out. */
    static List<WorldRule> parse(List<Map<?, ?>> entries, Consumer<String> problems) {
        List<WorldRule> rules = new ArrayList<>();
        int number = 0;
        for (Map<?, ?> entry : entries) {
            String where = "world-rules entry " + ++number;
            for (Object key : entry.keySet()) {
                if (!KEYS.contains(String.valueOf(key))) {
                    problems.accept(where + ": unknown setting '" + key + "'.");
                }
            }
            WorldList worlds = WorldList.of(names(entry.get("worlds")));
            if (worlds.isEmpty()) {
                problems.accept(where + " names no worlds, so it is ignored.");
                continue;
            }
            Object regenValue = entry.get("natural-regen");
            NaturalRegen regen = regenValue == null ? null : NaturalRegen.parse(String.valueOf(regenValue));
            if (regenValue != null && regen == null) {
                problems.accept(where + ": natural-regen '" + regenValue + "' is not 'vanilla', 'slow' or 'off'.");
            }
            rules.add(new WorldRule(worlds, bool(entry, "full-saturation", where, problems),
                    bool(entry, "allow-eating", where, problems), regen));
        }
        return rules;
    }

    private static List<String> names(Object value) {
        if (value instanceof Collection<?> many) {
            return many.stream().filter(v -> v != null).map(String::valueOf).toList();
        }
        return value == null ? List.of() : List.of(String.valueOf(value));
    }

    private static Boolean bool(Map<?, ?> entry, String key, String where, Consumer<String> problems) {
        Object value = entry.get(key);
        if (value == null || value instanceof Boolean) {
            return (Boolean) value;
        }
        problems.accept(where + ": " + key + " '" + value + "' is not true or false.");
        return null;
    }
}
