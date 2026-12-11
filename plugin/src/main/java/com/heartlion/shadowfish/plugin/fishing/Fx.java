package com.heartlion.shadowfish.plugin.fishing;

import java.util.Locale;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/** 粒子和音效：只发给 Effect.Range 格内的玩家。名字按 1.12.2 的枚举写，找不到就不放。 */
public final class Fx {
    private Fx() {
    }

    public static Sound sound(String name) {
        try {
            return Sound.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static void play(Location at, double range, String sound, float volume, float pitch) {
        Sound s = sound(sound);
        if (s == null || at == null || at.getWorld() == null) {
            return;
        }
        double r2 = range * range;
        for (Player p : at.getWorld().getPlayers()) {
            if (p.getLocation().distanceSquared(at) <= r2) {
                p.playSound(at, s, volume, pitch);
            }
        }
    }

    /** 只给自己听的提示音。 */
    public static void self(Player p, String sound, float volume, float pitch) {
        Sound s = sound(sound);
        if (s != null) {
            p.playSound(p.getLocation(), s, volume, pitch);
        }
    }

    public static void particle(Location at, double range, Particle particle, int count, double spread, double speed) {
        if (at == null || at.getWorld() == null) {
            return;
        }
        double r2 = range * range;
        for (Player p : at.getWorld().getPlayers()) {
            if (p.getLocation().distanceSquared(at) <= r2) {
                p.spawnParticle(particle, at, count, spread, spread * 0.4, spread, speed);
            }
        }
    }
}
