package com.heartlion.shadowfish.core;

import static org.junit.jupiter.api.Assertions.*;

import com.heartlion.shadowfish.core.config.EntryParser;
import com.heartlion.shadowfish.core.config.FishSettings;
import com.heartlion.shadowfish.core.config.Node;
import com.heartlion.shadowfish.core.model.BaitEntry;
import com.heartlion.shadowfish.core.model.FishEntry;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

class EntryParserTest {
    @Test
    void sampleFilesLoadWithoutErrors() throws Exception {
        EntryParser p = SampleConfigs.parser();
        EntryParser.Result<FishEntry> fish = p.fish(SampleConfigs.load("fish.yml"));
        EntryParser.Result<BaitEntry> baits = p.baits(SampleConfigs.load("bait.yml"));
        assertTrue(fish.errors.isEmpty(), fish.errors.toString());
        assertTrue(fish.warnings.isEmpty(), fish.warnings.toString());
        assertTrue(baits.errors.isEmpty(), baits.errors.toString());
        assertEquals(13, fish.entries.size());
        assertEquals(7, baits.entries.size());
        FishEntry rainbow = fish.entries.get("彩虹鱼");
        assertEquals("&d彩虹鱼", rainbow.name);
        assertEquals("RAW_FISH", rainbow.material);
        assertEquals(2.0, rainbow.exp);
        assertEquals("q e <player> fishing_dex.got_彩虹鱼", rainbow.commands.get(1));
        assertFalse(rainbow.junk);
        assertTrue(fish.entries.get("破靴子").junk);
        assertTrue(fish.entries.get("海草").junk);
        assertEquals(16, fish.entries.get("大白鲨").requirement.level);
        assertEquals(Integer.valueOf(1), baits.entries.get("机械饵").enchantments.get("DURABILITY"));
        EntryParser.addLiveBaits(baits.entries, fish.entries.values());
        assertTrue(baits.entries.get("小龙虾").live);
        assertEquals(8, baits.entries.size());
    }

    @Test
    void unknownKeysWarnAndBadEntrySkipped() {
        String yaml = "好鱼:\n  Name: '&a好鱼'\n  Material: RAW_FISH\n  Glow_Color: red\n  Bait: {谷物: {Possibility: 1}}\n"
                + "坏鱼:\n  Name: x\n  Material: NOT_A_THING\n  Bait: {谷物: {Possibility: 1}}\n"
                + "不是段落: 3\n";
        EntryParser p = new EntryParser((m, d) -> m.equals("NOT_A_THING") ? "材料 NOT_A_THING 不存在" : null,
                1, 20, 100, Arrays.asList("杂项"));
        EntryParser.Result<FishEntry> r = p.fish(new Node((Map<?, ?>) new Yaml().load(yaml)));
        assertEquals(1, r.entries.size());
        assertTrue(r.entries.containsKey("好鱼"));
        assertEquals(1, r.warnings.size());
        assertTrue(r.warnings.get(0).contains("Glow_Color"));
        assertEquals(2, r.errors.size());
        assertTrue(r.errors.get(0).contains("坏鱼"));
        assertEquals(1.0, r.entries.get("好鱼").exp, "缺省用 Default_Exp");
    }

    @Test
    void settingsReadPlanKeys() throws Exception {
        FishSettings s = FishSettings.parse(SampleConfigs.load("config.yml"));
        assertEquals(30, s.maxLevel);
        assertEquals(2, s.expA);
        assertEquals(10, s.expB);
        assertEquals(40, s.expC);
        assertEquals("贝", s.currency);
        assertFalse(s.autoCatch);
        assertFalse(s.testCommands);
        assertEquals("geco give {player} {amount}", s.sellCommand);
        assertEquals("vault", s.economy);
        assertFalse(s.sellByCommand());
        assertFalse(s.mysql());
        assertEquals("shadowfish_", s.tablePrefix());
        assertTrue(s.formats.containsKey("Distance"));
        assertNull(s.menuPermission.get("Main"));
        assertFalse(s.toString().contains("Password"));
    }

    @Test
    void settingsTolerateMissingSections() {
        Map<String, Object> root = new LinkedHashMap<String, Object>();
        FishSettings s = FishSettings.parse(new Node(root));
        assertEquals(30, s.maxLevel);
        assertTrue(s.realistic);
        assertEquals("[杂项]", s.junkTypes.toString());
    }
}
