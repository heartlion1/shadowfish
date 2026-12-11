package com.heartlion.shadowfish.core.logic;

/**
 * 钓鱼等级：从 L 级升到 L+1 级要 A·L² + B·L + C 经验（L 是当前等级，从 1 开始）。
 * exp 存的是「当前等级里攒了多少」。加经验可以连升多级；到满级后经验清零、不再增加。
 */
public final class LevelCurve {
    public final double a;
    public final double b;
    public final double c;
    public final int maxLevel;

    public LevelCurve(double a, double b, double c, int maxLevel) {
        this.a = a;
        this.b = b;
        this.c = c;
        this.maxLevel = Math.max(1, maxLevel);
    }

    /** 当前等级升下一级要多少经验（满级时为 0）。 */
    public double need(int level) {
        if (level >= maxLevel) {
            return 0;
        }
        return Math.max(1, a * level * level + b * level + c);
    }

    /** 一个等级 + 经验的值（不可变）。 */
    public static final class State {
        public final int level;
        public final double exp;

        public State(int level, double exp) {
            this.level = level;
            this.exp = exp;
        }
    }

    public State normalize(int level, double exp) {
        int lv = Math.max(1, Math.min(maxLevel, level));
        double e = exp;
        while (lv < maxLevel && e >= need(lv)) {
            e -= need(lv);
            lv++;
        }
        while (e < 0 && lv > 1) {
            lv--;
            e += need(lv);
        }
        if (lv >= maxLevel || e < 0) {
            e = 0;
        }
        return new State(lv, round(e));
    }

    public State add(int level, double exp, double amount) {
        return normalize(level, exp + amount);
    }

    private static double round(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }

    /** 等级加成：level 到 levelForMax 时拿满 max，之前按比例。 */
    public static double bonus(int level, double max, int levelForMax) {
        if (max <= 0) {
            return 0;
        }
        double ratio = levelForMax <= 0 ? 1 : Math.min(1.0, Math.max(0, level) / (double) levelForMax);
        return max * ratio;
    }
}
