package com.mystipixel.royalhunger;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldRuleTest {

    private final List<String> problems = new ArrayList<>();

    private HungerSettings load(String yaml) throws InvalidConfigurationException {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(yaml);
        return HungerSettings.of("blacklist", false, List.of("hardcore"))
                .withWorldRules(WorldRule.parse(config.getMapList("world-rules"), problems::add));
    }

    @Test
    void firstRuleThatSetsAValueWinsAndTheRestIsGlobal() throws InvalidConfigurationException {
        HungerSettings s = load("""
                world-rules:
                  - worlds: [Hub, spawn]
                    full-saturation: true
                  - worlds: "*"
                    full-saturation: false
                    natural-regen: slow
                """);
        assertEquals(new HungerSettings.Rules(true, true, NaturalRegen.SLOW), s.rulesIn("hub"));
        assertEquals(new HungerSettings.Rules(false, true, NaturalRegen.SLOW), s.rulesIn("mine"));
        assertEquals(Set.of("hub", "spawn", "hardcore"), s.exactWorldNames());
        assertTrue(problems.isEmpty(), problems.toString());
    }

    @Test
    void worldsWithoutARuleUseTheGlobalValues() throws InvalidConfigurationException {
        HungerSettings s = load("""
                world-rules:
                  - worlds: garden_*
                    allow-eating: false
                """);
        assertSame(s.global(), s.rulesIn("world"));
        assertEquals(20, s.rulesIn("garden_7").pinnedFoodLevel(true));
    }

    @Test
    void unquotedOffIsReadAsOff() throws InvalidConfigurationException {
        HungerSettings s = load("""
                world-rules:
                  - worlds: dungeon
                    natural-regen: off
                """);
        assertEquals(NaturalRegen.OFF, s.rulesIn("dungeon").naturalRegen());
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString("natural-regen: off");
        assertEquals(NaturalRegen.OFF, NaturalRegen.parse(config.getString("natural-regen")));
    }

    @Test
    void mistakesAreReportedAndLeftOut() throws InvalidConfigurationException {
        HungerSettings s = load("""
                world-rules:
                  - full-saturation: true
                  - worlds: hub
                    allow-eating: maybe
                    natural-regen: fast
                    saturation: true
                """);
        assertEquals(1, s.worldRuleCount());
        assertSame(s.global(), s.rulesIn("hub"));
        assertEquals(4, problems.size(), problems.toString());
    }
}
