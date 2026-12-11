package com.heartlion.shadowfish.core;

import static org.junit.jupiter.api.Assertions.*;

import com.heartlion.shadowfish.core.config.EntryParser;
import com.heartlion.shadowfish.core.logic.AntiAfk;
import com.heartlion.shadowfish.core.logic.LevelCurve;
import com.heartlion.shadowfish.core.logic.Roller;
import com.heartlion.shadowfish.core.logic.Sizes;
import com.heartlion.shadowfish.core.model.FishEntry;
import java.util.Collection;
import java.util.Random;
import org.junit.jupiter.api.Test;

class LogicTest {
    private static Collection<FishEntry> fish() throws Exception {
        EntryParser.Result<FishEntry> r = SampleConfigs.parser().fish(SampleConfigs.load("fish.yml"));
        return r.entries.values();
    }

    /** 验收 3：挂谷物、1 级，只出 Bait 含谷物且没有等级门槛（或 ≤1）的条目。 */
    @Test
    void grainAtLevelOne() throws Exception {
        Roller.Stats s = Roller.simulate(fish(), "谷物", 1, true, 0, 2000, new Random(1));
        assertTrue(s.counts.containsKey("彩虹鱼"));
        assertTrue(s.counts.containsKey("苦鱼"));
        assertFalse(s.counts.containsKey("金枪鱼"));
        assertFalse(s.counts.containsKey("巨齿鲨"));
        for (String id : s.counts.keySet()) {
            for (FishEntry f : fish()) {
                if (f.id.equals(id)) {
                    assertNotNull(f.chance("谷物"));
                    assertTrue(f.requirement.level <= 1);
                }
            }
        }
    }

    /** 验收 4：机械饵 16 级出深海档，15 级不出。 */
    @Test
    void mechanicalBaitNeedsLevel16() throws Exception {
        Roller.Stats at16 = Roller.simulate(fish(), "机械饵", 16, true, 0, 2000, new Random(2));
        assertTrue(at16.counts.containsKey("大白鲨"));
        assertTrue(at16.counts.containsKey("鲟鱼"));
        Roller.Stats at15 = Roller.simulate(fish(), "机械饵", 15, true, 0, 2000, new Random(3));
        assertFalse(at15.counts.containsKey("大白鲨"));
        assertFalse(at15.counts.containsKey("鲟鱼"));
    }

    @Test
    void junkExcludedWhenTreasureOff() throws Exception {
        Roller.Stats s = Roller.simulate(fish(), "谷物", 1, false, 0, 2000, new Random(4));
        assertFalse(s.counts.containsKey("破靴子"));
        assertFalse(s.counts.containsKey("海草"));
    }

    @Test
    void noBaitNoCandidates() throws Exception {
        assertNull(Roller.roll(fish(), null, 30, true, 0, new Random()).entry);
        assertNull(Roller.roll(fish(), "不存在的饵", 30, true, 0, new Random()).entry);
    }

    @Test
    void successRateAndEfficiency() throws Exception {
        Roller.Stats s = Roller.simulate(fish(), "机械饵", 16, true, 0, 20000, new Random(5));
        int[] shark = s.counts.get("大白鲨");
        double rate = shark[1] / (double) shark[0];
        assertEquals(0.40, rate, 0.05);
        Roller.Stats boosted = Roller.simulate(fish(), "机械饵", 16, true, 20, 20000, new Random(6));
        int[] b = boosted.counts.get("大白鲨");
        assertEquals(0.60, b[1] / (double) b[0], 0.05);
    }

    /** 验收 7：2L²+10L+40，连续升级，30 级封顶。 */
    @Test
    void levelCurve() {
        LevelCurve c = new LevelCurve(2, 10, 40, 30);
        assertEquals(52, c.need(1));
        assertEquals(68, c.need(2));
        LevelCurve.State s = c.add(1, 0, 52 + 68 + 10);
        assertEquals(3, s.level);
        assertEquals(10, s.exp, 1e-9);
        double all = 0;
        for (int l = 1; l < 30; l++) {
            all += c.need(l);
        }
        LevelCurve.State max = c.add(1, 0, all + 99999);
        assertEquals(30, max.level);
        assertEquals(0, max.exp);
        assertEquals(0, c.need(30));
        LevelCurve.State down = c.add(3, 5, -20);
        assertEquals(2, down.level);
        assertEquals(53, down.exp, 1e-9);
        LevelCurve.State floor = c.add(1, 5, -1000);
        assertEquals(1, floor.level);
        assertEquals(0, floor.exp);
        assertEquals(20, LevelCurve.bonus(30, 20, 30), 1e-9);
        assertEquals(10, LevelCurve.bonus(15, 20, 30), 1e-9);
        assertEquals(20, LevelCurve.bonus(40, 20, 30), 1e-9);
    }

    @Test
    void antiAfkBlocksAfterIdleCasts() {
        AntiAfk a = new AntiAfk(0.3, 3, 3);
        AntiAfk.Snap still = new AntiAfk.Snap("w", 0, 64, 0, 90, 10);
        a.onCast(still);
        assertTrue(a.onCatch(still));
        a.onCast(still);
        assertTrue(a.onCatch(still));
        a.onCast(still);
        assertTrue(a.onCatch(still));
        a.onCast(still);
        assertFalse(a.onCatch(still), "连续没动 → 不出鱼");
        assertTrue(a.blocked());
        AntiAfk.Snap turned = new AntiAfk.Snap("w", 0, 64, 0, 100, 10);
        a.onCast(turned);
        assertTrue(a.onCatch(turned), "转了视角 → 解除");
        assertEquals(0, a.idle());
    }

    @Test
    void sellRounding() {
        assertEquals(7, Sizes.sellAmount(2.5, 3, "FLOOR", 0));
        assertEquals(8, Sizes.sellAmount(2.5, 3, "ROUND", 0));
        assertEquals(8, Sizes.sellAmount(2.4, 3, "CEIL", 0));
        assertEquals(7.5, Sizes.sellAmount(2.5, 3, "NONE", 0));
        assertEquals(0.6, Sizes.sellAmount(0.2, 3, "FLOOR", 1), 1e-9);
        assertEquals("7", Sizes.money(7.0));
        assertEquals("7.5", Sizes.money(7.5));
        double[] lw = Sizes.roll(18, 0.4, new Random(7));
        assertTrue(lw[0] > 18 * 0.55 && lw[0] < 18 * 1.55);
        assertTrue(lw[1] >= 0);
    }
}
