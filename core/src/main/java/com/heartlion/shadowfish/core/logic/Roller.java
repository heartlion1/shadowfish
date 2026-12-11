package com.heartlion.shadowfish.core.logic;

import com.heartlion.shadowfish.core.model.BaitChance;
import com.heartlion.shadowfish.core.model.FishEntry;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 抽鱼：候选是「当前饵写在它的 Bait 下、等级够」的条目，按 Possibility 加权抽一条，再按 Success_Rate 判定钓没钓上。
 * 权限门槛（Requirement.Permission）按计划是在钓获时判定，不在这里筛。
 */
public final class Roller {
    /** 一次抽取的结果；entry 为 null 表示没有任何候选。 */
    public static final class Roll {
        public final FishEntry entry;
        public final double successRate;
        public final boolean success;

        Roll(FishEntry entry, double successRate, boolean success) {
            this.entry = entry;
            this.successRate = successRate;
            this.success = success;
        }
    }

    /** 模拟统计：条目 → {出现次数, 成功次数}。 */
    public static final class Stats {
        public final Map<String, int[]> counts = new LinkedHashMap<String, int[]>();
        public int none;
    }

    private Roller() {
    }

    public static List<FishEntry> candidates(Collection<FishEntry> all, String baitId, int level, boolean includeJunk) {
        List<FishEntry> out = new ArrayList<FishEntry>();
        if (baitId == null) {
            return out;
        }
        for (FishEntry f : all) {
            if (!includeJunk && f.junk) {
                continue;
            }
            BaitChance c = f.chance(baitId);
            if (c == null || c.possibility <= 0) {
                continue;
            }
            if (!f.requirement.levelOk(level)) {
                continue;
            }
            out.add(f);
        }
        return out;
    }

    /**
     * 抽一次。efficiencyBonus 是加到成功率上的百分点（等级「效率」加成）。
     */
    public static Roll roll(Collection<FishEntry> all, String baitId, int level, boolean includeJunk,
                            double efficiencyBonus, Random random) {
        List<FishEntry> cands = candidates(all, baitId, level, includeJunk);
        double total = 0;
        for (FishEntry f : cands) {
            total += f.chance(baitId).possibility;
        }
        if (cands.isEmpty() || total <= 0) {
            return new Roll(null, 0, false);
        }
        double r = random.nextDouble() * total;
        FishEntry picked = cands.get(cands.size() - 1);
        for (FishEntry f : cands) {
            r -= f.chance(baitId).possibility;
            if (r < 0) {
                picked = f;
                break;
            }
        }
        double rate = Math.min(100, picked.chance(baitId).successRate + Math.max(0, efficiencyBonus));
        boolean ok = random.nextDouble() * 100 < rate;
        return new Roll(picked, rate, ok);
    }

    public static Stats simulate(Collection<FishEntry> all, String baitId, int level, boolean includeJunk,
                                 double efficiencyBonus, int times, Random random) {
        Stats s = new Stats();
        for (int i = 0; i < times; i++) {
            Roll r = roll(all, baitId, level, includeJunk, efficiencyBonus, random);
            if (r.entry == null) {
                s.none++;
                continue;
            }
            int[] c = s.counts.get(r.entry.id);
            if (c == null) {
                c = new int[2];
                s.counts.put(r.entry.id, c);
            }
            c[0]++;
            if (r.success) {
                c[1]++;
            }
        }
        return s;
    }
}
