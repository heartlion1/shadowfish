package com.heartlion.shadowfish.core.logic;

/**
 * 防挂机：每一竿记下抛竿时的位置和视角。上钩时如果「这一竿抛出到现在」和「上一竿到这一竿」都没有移动、也没转视角，
 * 就算一竿「没动」。连续没动的竿数达到上限后不再出鱼，直到玩家动一下。
 */
public final class AntiAfk {
    /** 一个位置 + 视角。 */
    public static final class Snap {
        public final String world;
        public final double x;
        public final double y;
        public final double z;
        public final float yaw;
        public final float pitch;

        public Snap(String world, double x, double y, double z, float yaw, float pitch) {
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.pitch = pitch;
        }
    }

    private final double minMove;
    private final double minRotate;
    private final int maxIdle;
    private Snap previousCast;
    private Snap cast;
    private int idle;

    public AntiAfk(double minMove, double minRotate, int maxIdle) {
        this.minMove = minMove;
        this.minRotate = minRotate;
        this.maxIdle = Math.max(1, maxIdle);
    }

    public void onCast(Snap s) {
        previousCast = cast;
        cast = s;
    }

    /**
     * 上钩（要出鱼）时调用一次。返回 true 表示可以出鱼。
     */
    public boolean onCatch(Snap now) {
        boolean changed;
        if (cast == null || previousCast == null) {
            changed = true;
        } else {
            changed = moved(cast, now) || moved(previousCast, cast);
        }
        if (changed) {
            idle = 0;
        } else {
            idle++;
        }
        return idle < maxIdle;
    }

    /** 现在是不是已经被挡住（给测试指令看，不改状态）。 */
    public boolean blocked() {
        return idle >= maxIdle;
    }

    public int idle() {
        return idle;
    }

    boolean moved(Snap a, Snap b) {
        if (a.world == null ? b.world != null : !a.world.equals(b.world)) {
            return true;
        }
        double dx = a.x - b.x;
        double dy = a.y - b.y;
        double dz = a.z - b.z;
        if (Math.sqrt(dx * dx + dy * dy + dz * dz) >= minMove) {
            return true;
        }
        return angle(a.yaw, b.yaw) >= minRotate || Math.abs(a.pitch - b.pitch) >= minRotate;
    }

    static double angle(float a, float b) {
        double d = Math.abs(a - b) % 360.0;
        return d > 180 ? 360 - d : d;
    }
}
