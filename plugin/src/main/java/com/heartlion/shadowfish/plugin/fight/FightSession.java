package com.heartlion.shadowfish.plugin.fight;

import com.heartlion.shadowfish.core.logic.FightSim;
import com.heartlion.shadowfish.core.model.FishEntry;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;

/** 一场正在进行的搏鱼。 */
public final class FightSession {
    public final Player player;
    public final FishHook hook;
    public final FishEntry entry;
    public final String baitId;
    public final FightSim sim;
    /** 鱼钩落水的高度（水面），鱼和实体都在这个高度附近移动。 */
    final double surfaceY;
    Entity visual;
    FightView view;
    long lastReelTick = -100;
    long tick;
    String hint = "";
    int hintTicks;

    FightSession(Player player, FishHook hook, FishEntry entry, String baitId, FightSim sim) {
        this.player = player;
        this.hook = hook;
        this.entry = entry;
        this.baitId = baitId;
        this.sim = sim;
        Location l = hook.getLocation();
        this.surfaceY = l.getY();
    }

    /** 当前提示（挣扎 / 歇气 / 掉头）。 */
    public String hint() {
        return hint;
    }
}
