package com.mystipixel.royalhunger;

/** A player's own hunger, kept while they are somewhere it is switched off. Stored as "food;saturation;exhaustion". */
record SavedHunger(int food, float saturation, float exhaustion) {

    /** What vanilla gives a player who respawns. */
    static final SavedHunger RESPAWNED = new SavedHunger(20, 5f, 0f);

    /** Brought within vanilla's limits, which other plugins can exceed. */
    static SavedHunger of(int food, float saturation, float exhaustion) {
        return new SavedHunger(Math.clamp(food, 0, 20), Math.clamp(saturation, 0f, 20f), Math.clamp(exhaustion, 0f, 40f));
    }

    String encode() {
        return food + ";" + saturation + ";" + exhaustion;
    }

    /** Null when the text is missing or not something {@link #encode} wrote. */
    static SavedHunger decode(String text) {
        if (text == null) {
            return null;
        }
        String[] parts = text.split(";");
        if (parts.length != 3) {
            return null;
        }
        try {
            int food = Integer.parseInt(parts[0]);
            float saturation = Float.parseFloat(parts[1]);
            float exhaustion = Float.parseFloat(parts[2]);
            if (food < 0 || food > 20 || !(saturation >= 0f && saturation <= 20f)
                    || !(exhaustion >= 0f && exhaustion <= 40f)) {
                return null;
            }
            return new SavedHunger(food, saturation, exhaustion);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
