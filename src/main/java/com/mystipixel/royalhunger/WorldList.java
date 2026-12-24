package com.mystipixel.royalhunger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

// World names from the config, matched case-insensitively; * matches any run of characters.
final class WorldList {

    private final Set<String> exact;        // lower-cased
    private final List<Pattern> patterns;   // one per distinct entry containing *

    private WorldList(Set<String> exact, List<Pattern> patterns) {
        this.exact = Set.copyOf(exact);
        this.patterns = List.copyOf(patterns);
    }

    static WorldList of(Collection<String> names) {
        Set<String> exact = new HashSet<>();
        Set<String> globs = new HashSet<>();
        List<Pattern> patterns = new ArrayList<>();
        for (String entry : names) {
            if (entry == null || entry.isBlank()) {
                continue;
            }
            String name = entry.trim().toLowerCase(Locale.ROOT);
            if (name.indexOf('*') < 0) {
                exact.add(name);
            } else if (globs.add(name)) {
                patterns.add(glob(name));
            }
        }
        return new WorldList(exact, patterns);
    }

    // everything but * is literal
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

    boolean contains(String worldName) {
        if (worldName == null) {
            return false;
        }
        String name = worldName.toLowerCase(Locale.ROOT);
        if (exact.contains(name)) {
            return true;
        }
        for (Pattern p : patterns) {
            if (p.matcher(name).matches()) {
                return true;
            }
        }
        return false;
    }

    int size() {
        return exact.size() + patterns.size();
    }

    boolean isEmpty() {
        return size() == 0;
    }

    /** The entries without a *, lower-cased. */
    Set<String> exactNames() {
        return exact;
    }
}
