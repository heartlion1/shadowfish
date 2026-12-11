package com.heartlion.shadowfish.core.model;

/** 某条鱼在挂某种饵时的上钩权重和捕获成功率（%）。 */
public final class BaitChance {
    public final double possibility;
    public final double successRate;

    public BaitChance(double possibility, double successRate) {
        this.possibility = possibility;
        this.successRate = successRate;
    }
}
