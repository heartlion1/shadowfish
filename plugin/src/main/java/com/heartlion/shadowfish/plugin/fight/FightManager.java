package com.heartlion.shadowfish.plugin.fight;

import com.heartlion.shadowfish.core.config.FishSettings;
import com.heartlion.shadowfish.core.logic.FightSim;
import com.heartlion.shadowfish.core.logic.LevelCurve;
import com.heartlion.shadowfish.core.model.FishEntry;
import com.heartlion.shadowfish.plugin.fishing.Fx;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;

/**
 * 拟真搏鱼：上钩后鱼钩留在水里，玩家右键（又一次 PlayerFishEvent，被取消）算收线，左键算松线。
 * 每 2 个游戏刻推进一次 {@link FightSim}，移动鱼钩和水下实体，刷新 HUD。
 */
public final class FightManager {
    public static final String VISUAL_TAG = "shadowfish_visual";
    private final Plugin plugin;
    private final Map<UUID, FightSession> sessions = new ConcurrentHashMap<UUID, FightSession>();
    private final Random random = new Random();
    private final Function<Player, FightView> views;
    private final BiConsumer<FightSession, FightSim.Outcome> onEnd;
    private FishSettings settings;
    private long now;
    private int task = -1;

    public FightManager(Plugin plugin, FishSettings settings, Function<Player, FightView> views,
                        BiConsumer<FightSession, FightSim.Outcome> onEnd) {
        this.plugin = plugin;
        this.settings = settings;
        this.views = views;
        this.onEnd = onEnd;
    }

    public void settings(FishSettings s) {
        this.settings = s;
    }

    public void startTask() {
        if (task == -1) {
            task = Bukkit.getScheduler().runTaskTimer(plugin, this::tickAll, 2L, 2L).getTaskId();
        }
    }

    public boolean fighting(Player p) {
        return sessions.containsKey(p.getUniqueId());
    }

    public FightSession session(Player p) {
        return sessions.get(p.getUniqueId());
    }

    /** 开打。level 用来算耐力和速度加成。 */
    public FightSession start(Player p, FishHook hook, FishEntry entry, String baitId, int level) {
        FightSim.Params params = new FightSim.Params();
        double hookDistance = horizontal(p.getLocation(), hook.getLocation());
        params.startDistance = Math.max(settings.fightStartDistance, Math.min(30, hookDistance));
        params.power = entry.power;
        params.maxPower = entry.maxPower;
        double endurance = LevelCurve.bonus(level, settings.maxBonusEndurance, settings.levelBonusEndurance);
        double speed = LevelCurve.bonus(level, settings.maxBonusSpeed, settings.levelBonusSpeed);
        params.maxTension = settings.rodMaxTension * (1 + endurance / 100.0);
        params.pull = settings.rodPull;
        params.reelStep = 0.5 * settings.rodReelSpeed * (1 + speed / 100.0) * params.startDistance / 12.0;
        params.aggressive = settings.fishAggressive;
        params.clever = settings.fishClever;
        params.turnAroundChance = settings.turnAroundChance;
        params.timeoutTicks = Math.max(10, settings.fightTimeoutSeconds) * 10;
        FightSession s = new FightSession(p, hook, entry, baitId, new FightSim(params, random));
        s.tick = 0;
        sessions.put(p.getUniqueId(), s);
        spawnVisual(s);
        s.view = views.apply(p);
        try {
            s.view.start(s);
        } catch (RuntimeException | LinkageError e) {
            plugin.getLogger().log(Level.FINE, "搏鱼界面出错", e);
        }
        return s;
    }

    public void reel(Player p) {
        FightSession s = sessions.get(p.getUniqueId());
        if (s == null) {
            return;
        }
        s.lastReelTick = now;
        s.sim.reel();
        Fx.particle(s.hook.getLocation(), settings.effectRange, Particle.WATER_SPLASH, 6, 0.2, 0.05);
        Fx.self(p, "ENTITY_BOBBER_RETRIEVE", 0.4f, 1.4f);
        if (s.sim.turned()) {
            hint(s, "turn");
        }
        check(s);
    }

    /** 左键松线。右键会顺带发一个假的左键（挥手），刚收过线的 3 刻内不算。 */
    public void release(Player p) {
        FightSession s = sessions.get(p.getUniqueId());
        if (s == null || now - s.lastReelTick <= 3) {
            return;
        }
        s.sim.release();
        Fx.self(p, "ENTITY_BOBBER_THROW", 0.3f, 0.7f);
        check(s);
    }

    private void hint(FightSession s, String key) {
        s.hint = key;
        s.hintTicks = key.equals("turn") ? 10 : 0;
    }

    private void tickAll() {
        now += 2;
        if (sessions.isEmpty()) {
            return;
        }
        for (FightSession s : new ArrayList<FightSession>(sessions.values())) {
            try {
                tick(s);
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.WARNING, "搏鱼出错，按脱钩处理", e);
                end(s, FightSim.Outcome.ESCAPE);
            }
        }
    }

    private static boolean holdingRod(Player p) {
        ItemStack main = p.getInventory().getItemInMainHand();
        ItemStack off = p.getInventory().getItemInOffHand();
        return (main != null && main.getType() == Material.FISHING_ROD)
                || (off != null && off.getType() == Material.FISHING_ROD);
    }

    private void tick(FightSession s) {
        s.tick++;
        Player p = s.player;
        if (!p.isOnline() || p.isDead()) {
            end(s, null);
            return;
        }
        if (!s.hook.isValid() || !holdingRod(p) || !p.getWorld().equals(s.hook.getWorld())) {
            end(s, FightSim.Outcome.ESCAPE);
            return;
        }
        boolean wasPulling = s.sim.pulling();
        FightSim.Outcome o = s.sim.tick();
        if (s.hintTicks > 0) {
            s.hintTicks--;
        } else {
            s.hint = s.sim.pulling() ? "pull" : "rest";
        }
        if (!wasPulling && s.sim.pulling()) {
            Fx.play(s.hook.getLocation(), settings.effectRange, "ENTITY_GENERIC_SPLASH", 0.5f, 1.2f);
        }
        moveFish(s);
        if (s.sim.pulling() && s.tick % 4 == 0) {
            Fx.particle(s.hook.getLocation(), settings.effectRange, Particle.WATER_WAKE, 8, 0.4, 0.02);
        }
        if (s.sim.tensionRatio() > 0.85 && s.tick % 3 == 0) {
            Fx.self(p, "BLOCK_NOTE_HAT", 0.5f, 1.8f);
        }
        if (o != FightSim.Outcome.NONE) {
            end(s, o);
            return;
        }
        if (s.view != null) {
            try {
                s.view.update(s);
            } catch (RuntimeException | LinkageError e) {
                plugin.getLogger().log(Level.FINE, "搏鱼界面出错", e);
            }
        }
    }

    private void check(FightSession s) {
        if (s.sim.outcome() != FightSim.Outcome.NONE) {
            end(s, s.sim.outcome());
        } else if (s.view != null) {
            try {
                s.view.update(s);
            } catch (RuntimeException | LinkageError e) {
                plugin.getLogger().log(Level.FINE, "搏鱼界面出错", e);
            }
        }
    }

    /** 把鱼钩和水下实体放到「玩家朝鱼钩方向、当前距离」的位置（只在水里移动）。 */
    private void moveFish(FightSession s) {
        Location eye = s.player.getLocation();
        Location hook = s.hook.getLocation();
        Vector dir = new Vector(hook.getX() - eye.getX(), 0, hook.getZ() - eye.getZ());
        if (dir.lengthSquared() < 0.01) {
            dir = eye.getDirection().setY(0);
        }
        if (dir.lengthSquared() < 0.01) {
            return;
        }
        dir.normalize();
        double d = Math.max(1.5, s.sim.distance());
        double wobble = s.sim.pulling() ? Math.sin(s.tick * 0.7) * 0.6 : 0;
        Vector side = new Vector(-dir.getZ(), 0, dir.getX()).multiply(wobble);
        Location target = eye.clone().add(dir.multiply(d)).add(side);
        target.setY(s.surfaceY);
        Block b = target.getBlock();
        Block below = target.clone().add(0, -0.6, 0).getBlock();
        boolean water = isWater(b) || isWater(below);
        if (water) {
            target.setYaw(hook.getYaw());
            target.setPitch(hook.getPitch());
            s.hook.teleport(target);
            s.hook.setVelocity(new Vector(0, 0, 0));
        }
        if (s.visual != null && s.visual.isValid()) {
            Location v = (water ? target : hook).clone().add(0, -0.9, 0);
            v.setYaw((float) Math.toDegrees(Math.atan2(-dir.getX(), dir.getZ())) + 180f);
            s.visual.teleport(v);
        }
    }

    private static boolean isWater(Block b) {
        Material m = b.getType();
        return m == Material.WATER || m == Material.STATIONARY_WATER;
    }

    private void spawnVisual(FightSession s) {
        if (!settings.fightEntity) {
            return;
        }
        EntityType type;
        try {
            type = EntityType.valueOf(settings.fishEntityType.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            type = EntityType.SQUID;
        }
        if (!type.isAlive() || !type.isSpawnable()) {
            type = EntityType.SQUID;
        }
        Location at = s.hook.getLocation().clone().add(0, -0.9, 0);
        if (!isWater(at.getBlock())) {
            return;
        }
        try {
            Entity e = at.getWorld().spawnEntity(at, type);
            e.setSilent(true);
            e.setInvulnerable(true);
            e.setGravity(false);
            e.addScoreboardTag(VISUAL_TAG);
            if (e instanceof LivingEntity) {
                LivingEntity le = (LivingEntity) e;
                le.setAI(false);
                le.setCollidable(false);
                le.setRemoveWhenFarAway(true);
            }
            if (settings.showFishName) {
                e.setCustomName(com.heartlion.shadowfish.core.text.Template.color(
                        settings.formatName.replace("{fish}", s.entry.name)));
                e.setCustomNameVisible(true);
            }
            s.visual = e;
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.FINE, "放不了搏鱼实体", e);
        }
    }

    /** 结束一场搏鱼。outcome 为 null 表示玩家下线等，不发结果。 */
    void end(FightSession s, FightSim.Outcome outcome) {
        if (!sessions.remove(s.player.getUniqueId(), s)) {
            return;
        }
        if (s.view != null) {
            try {
                s.view.end(s);
            } catch (RuntimeException | LinkageError e) {
                plugin.getLogger().log(Level.FINE, "搏鱼界面出错", e);
            }
        }
        if (s.visual != null) {
            s.visual.remove();
        }
        if (s.hook.isValid()) {
            s.hook.remove();
        }
        if (outcome != null) {
            onEnd.accept(s, outcome);
        }
    }

    public void stop(Player p) {
        FightSession s = sessions.get(p.getUniqueId());
        if (s != null) {
            end(s, null);
        }
    }

    public void stopAll() {
        List<FightSession> all = new ArrayList<FightSession>(sessions.values());
        for (FightSession s : all) {
            end(s, null);
        }
        if (task != -1) {
            Bukkit.getScheduler().cancelTask(task);
            task = -1;
        }
    }

    private static double horizontal(Location a, Location b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }
}
