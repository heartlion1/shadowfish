package com.heartlion.shadowfish.core;

import static org.junit.jupiter.api.Assertions.*;

import com.heartlion.shadowfish.core.logic.FightSim;
import java.util.EnumMap;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** 验收 11 的四种结局在数值上都能出现：会玩的人能钓上，一直狂按会断线，不管它会脱钩。 */
class FightSimTest {
    private static FightSim.Params params() {
        FightSim.Params p = new FightSim.Params();
        p.power = 30;
        p.maxPower = 100;
        return p;
    }

    private static Map<FightSim.Outcome, Integer> run(String strategy, int rounds) {
        Map<FightSim.Outcome, Integer> m = new EnumMap<FightSim.Outcome, Integer>(FightSim.Outcome.class);
        for (int i = 0; i < rounds; i++) {
            FightSim f = new FightSim(params(), new Random(i));
            FightSim.Outcome o = FightSim.Outcome.NONE;
            int tick = 0;
            while (o == FightSim.Outcome.NONE) {
                tick++;
                if (strategy.equals("smart")) {
                    // 歇气时每 0.2 秒收一次线；挣扎时把张力稳在中间：过半就松线，太松就轻收一下
                    if (!f.pulling()) {
                        if (f.tensionRatio() < 0.6 && tick % 2 == 0) {
                            f.reel();
                        }
                    } else if (f.tensionRatio() > 0.55) {
                        f.release();
                    } else if (f.tensionRatio() < 0.3 && tick % 4 == 0) {
                        f.reel();
                    }
                } else if (strategy.equals("spam")) {
                    f.reel();
                    f.reel();
                }
                o = f.outcome() != FightSim.Outcome.NONE ? f.outcome() : f.tick();
            }
            Integer n = m.get(o);
            m.put(o, n == null ? 1 : n + 1);
        }
        return m;
    }

    @Test
    void smartPlayerUsuallyCatches() {
        Map<FightSim.Outcome, Integer> m = run("smart", 200);
        Integer caught = m.get(FightSim.Outcome.CATCH);
        assertNotNull(caught, m.toString());
        assertTrue(caught >= 150, m.toString());
    }

    @Test
    void spammingBreaksTheLine() {
        Map<FightSim.Outcome, Integer> m = run("spam", 100);
        Integer broke = m.get(FightSim.Outcome.BREAK);
        assertNotNull(broke, m.toString());
        assertTrue(broke >= 80, m.toString());
    }

    @Test
    void idleLetsTheFishEscape() {
        Map<FightSim.Outcome, Integer> m = run("idle", 100);
        assertNull(m.get(FightSim.Outcome.CATCH), m.toString());
        assertNull(m.get(FightSim.Outcome.BREAK), m.toString());
    }

    @Test
    void releaseLowersTension() {
        FightSim f = new FightSim(params(), new Random(1));
        f.reel();
        f.reel();
        double before = f.tension();
        f.release();
        assertTrue(f.tension() < before);
    }
}
