package com.mystipixel.royalhunger;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EatingBlacklistTest {

    @Test
    void materialKeysIgnoreCaseSpaceAndTheMinecraftNamespace() {
        assertEquals("sweet_berries", HungerSettings.materialKey(" minecraft:Sweet_Berries "));
        assertEquals("carrot", HungerSettings.materialKey("CARROT"));
        assertNull(HungerSettings.materialKey("  "));
        assertNull(HungerSettings.materialKey(null));
    }

    @Test
    void listedFoodsAreBlacklistedAndOthersAreNot() {
        HungerSettings s = HungerSettings.of("blacklist", false, true, List.of(),
                Arrays.asList("carrot", "MINECRAFT:POTATO", "", null));
        assertTrue(s.eatingBlacklisted("carrot"));
        assertTrue(s.eatingBlacklisted("potato"));
        assertFalse(s.eatingBlacklisted("cooked_beef"));
        assertFalse(s.eatingBlacklisted(null));
        assertEquals(2, s.eatingBlacklist().size());
    }

    @Test
    void oldFactoriesHaveAnEmptyBlacklist() {
        assertTrue(HungerSettings.of("blacklist", true, List.of()).eatingBlacklist().isEmpty());
    }

    @Test
    void exactWorldNamesLeaveOutGlobs() {
        HungerSettings s = HungerSettings.of("blacklist", false, List.of("Hub", "garden_*"));
        assertEquals(Set.of("hub"), s.exactWorldNames());
    }

    @Test
    void shippedConfigHasSaturationOffAndPlantablesBlacklisted() throws IOException, InvalidConfigurationException {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(Files.readString(Path.of("src", "main", "resources", "config.yml")));
        assertFalse(config.getBoolean("full-saturation", true));
        assertTrue(config.getBoolean("allow-eating", false));
        assertFalse(config.getBoolean("restore-on-leave", true));
        assertFalse(config.getBoolean("bypass-permission", true));
        assertTrue(config.isList("world-rules") && config.getMapList("world-rules").isEmpty());
        assertEquals(List.of("carrot", "potato", "sweet_berries", "glow_berries"), config.getStringList("eating-blacklist"));
    }
}
