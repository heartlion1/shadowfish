package com.heartlion.shadowfish.plugin.fight;

/** 搏鱼时给玩家看的东西：ShadowUI HUD，或者 actionbar / bossbar。 */
public interface FightView {
    void start(FightSession s);

    void update(FightSession s);

    void end(FightSession s);
}
