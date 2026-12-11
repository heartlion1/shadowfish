package com.heartlion.shadowfish.core.logic;

import java.util.Random;

/**
 * 拟真搏鱼的数值模拟（不依赖 Bukkit，单元测试能直接跑）。
 * <p>
 * 插件每 2 个游戏刻（0.1 秒）调一次 {@link #tick()}；玩家右键一次调 {@link #reel()}（收线），左键一次调 {@link #release()}（松线）。
 * <ul>
 *   <li>鱼在「挣扎」和「歇气」之间切换：挣扎时把线往外拉（张力上升、距离变远），歇气时可以放心收线；</li>
 *   <li>挣扎时还硬收线，张力涨得很快，超过上限就<b>断线</b>；</li>
 *   <li>一秒多不收线，线就松了：鱼拉不紧线，只会越游越远；</li>
 *   <li>线太松（张力很低）而鱼在挣扎，鱼的力道会恢复上涨，涨到 Max_Power 就<b>脱钩</b>；张力保持在中间时鱼越拉越累；</li>
 *   <li>距离收到 0 就<b>钓获</b>；超时、或者鱼跑得太远也算脱钩。</li>
 * </ul>
 * 「凶猛」的鱼更爱挣扎；「狡猾」的鱼在你收线时有几率突然掉头猛拉（Default_Chance_Turn_Around，%）。
 */
public final class FightSim {
    public enum Outcome { NONE, CATCH, BREAK, ESCAPE, TIMEOUT }

    /** 一场搏鱼的参数。 */
    public static final class Params {
        public double startDistance = 12;
        public double power = 20;
        public double maxPower = 100;
        public double maxTension = 100;
        /** 右键一次加多少张力（鱼歇气时按 0.6 倍，挣扎时 1.6 倍）。 */
        public double pull = 12;
        /** 右键一次收多少米（鱼挣扎时按 0.3 倍）。 */
        public double reelStep = 0.5;
        public boolean aggressive = true;
        public boolean clever = true;
        /** 掉头几率（%），每次收线时判定。 */
        public double turnAroundChance = 10;
        public int timeoutTicks = 600;
    }

    private final Params p;
    private final Random random;
    private double distance;
    private double tension;
    private double power;
    private boolean pulling;
    private boolean turned;
    private int ticks;
    /** 距上次收线过了几刻；线一松（久不收线）鱼就拉不紧线，只会往外跑。 */
    private int sinceReel = 99;
    private Outcome outcome = Outcome.NONE;

    public FightSim(Params p, Random random) {
        this.p = p;
        this.random = random;
        this.distance = p.startDistance;
        this.power = Math.min(p.power, p.maxPower - 1);
        this.tension = p.maxTension * 0.2;
    }

    public void reel() {
        if (outcome != Outcome.NONE) {
            return;
        }
        if (!pulling && p.clever && random.nextDouble() * 100 < p.turnAroundChance * 0.5) {
            pulling = true;
            turned = true;
            tension += p.maxTension * 0.12;
        }
        sinceReel = 0;
        tension += p.pull * (pulling ? 1.6 : 0.6);
        distance -= p.reelStep * (pulling ? 0.3 : 1.0);
        check();
    }

    public void release() {
        if (outcome != Outcome.NONE) {
            return;
        }
        tension = Math.max(0, tension - p.maxTension * 0.25);
        power += 1.0;
        distance += 0.2;
        check();
    }

    public Outcome tick() {
        if (outcome != Outcome.NONE) {
            return outcome;
        }
        ticks++;
        turned = false;
        double startChance = p.aggressive ? 0.06 : 0.035;
        if (pulling) {
            if (random.nextDouble() < 0.07) {
                pulling = false;
            }
        } else if (random.nextDouble() < startChance) {
            pulling = true;
        }
        double ratio = power / p.maxPower;
        sinceReel++;
        double taut = Math.max(0, 1 - sinceReel / 10.0);
        if (pulling) {
            tension += (1.2 + 4.0 * ratio) * taut - 1.0;
            distance += 0.05 + 0.08 * (1 - taut);
        } else {
            tension -= 3.0;
        }
        tension = Math.max(0, tension);
        double t = tension / p.maxTension;
        if (t < 0.15) {
            power += pulling ? 0.8 : 0.15;
        } else if (t >= 0.25 && t <= 0.9) {
            power = Math.max(p.power * 0.5, power - 0.25);
        }
        if (ticks >= p.timeoutTicks) {
            outcome = Outcome.TIMEOUT;
            return outcome;
        }
        check();
        return outcome;
    }

    private void check() {
        if (outcome != Outcome.NONE) {
            return;
        }
        if (tension >= p.maxTension) {
            outcome = Outcome.BREAK;
        } else if (power >= p.maxPower) {
            outcome = Outcome.ESCAPE;
        } else if (distance <= 0) {
            distance = 0;
            outcome = Outcome.CATCH;
        } else if (distance > p.startDistance * 2.5) {
            outcome = Outcome.ESCAPE;
        }
    }

    public Outcome outcome() {
        return outcome;
    }

    public double distance() {
        return Math.max(0, distance);
    }

    public double startDistance() {
        return p.startDistance;
    }

    public double tension() {
        return tension;
    }

    public double maxTension() {
        return p.maxTension;
    }

    public double power() {
        return power;
    }

    public double maxPower() {
        return p.maxPower;
    }

    /** 鱼正在挣扎。 */
    public boolean pulling() {
        return pulling;
    }

    /** 这一刻鱼刚掉头（给特效用）。 */
    public boolean turned() {
        return turned;
    }

    public int ticks() {
        return ticks;
    }

    public double tensionRatio() {
        return Math.max(0, Math.min(1, tension / p.maxTension));
    }

    public double powerRatio() {
        return Math.max(0, Math.min(1, power / p.maxPower));
    }

    /** 0 = 刚开始那么远，1 = 收到脚下。 */
    public double progress() {
        return Math.max(0, Math.min(1, 1 - distance / p.startDistance));
    }
}
