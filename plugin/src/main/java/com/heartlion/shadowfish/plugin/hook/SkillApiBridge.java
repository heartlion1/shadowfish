package com.heartlion.shadowfish.plugin.hook;

import java.lang.reflect.Method;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.Plugin;

/**
 * 钓获时给 SkillAPI 职业经验（Support.Enable_SkillAPI）。反射调
 * SkillAPI.getPlayerData(OfflinePlayer).giveExp(double, ExpSource)。只按公开 API 写的，没在服务器上跑过。
 */
public final class SkillApiBridge {
    private final Logger log;
    private Method getData;
    private Method giveExp;
    private Object source;
    private boolean tried;

    public SkillApiBridge(Logger log) {
        this.log = log;
    }

    private boolean hook() {
        if (tried) {
            return giveExp != null;
        }
        tried = true;
        Plugin p = Bukkit.getPluginManager().getPlugin("SkillAPI");
        if (p == null || !p.isEnabled()) {
            log.warning("开了 Support.Enable_SkillAPI，但服务器上没有启用的 SkillAPI");
            return false;
        }
        try {
            ClassLoader cl = p.getClass().getClassLoader();
            Class<?> api = Class.forName("com.sucy.skill.SkillAPI", true, cl);
            getData = api.getMethod("getPlayerData", OfflinePlayer.class);
            Class<?> src = Class.forName("com.sucy.skill.api.enums.ExpSource", true, cl);
            Object s;
            try {
                s = src.getField("SPECIAL").get(null);
            } catch (NoSuchFieldException e) {
                s = src.getField("COMMAND").get(null);
            }
            source = s;
            giveExp = getData.getReturnType().getMethod("giveExp", double.class, src);
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            log.log(Level.WARNING, "对接 SkillAPI 失败，不给职业经验", e);
            giveExp = null;
            return false;
        }
    }

    public void give(OfflinePlayer player, double exp) {
        if (exp <= 0 || !hook()) {
            return;
        }
        try {
            Object data = getData.invoke(null, player);
            if (data != null) {
                giveExp.invoke(data, exp, source);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            log.log(Level.FINE, "给 SkillAPI 经验失败", e);
        }
    }

    public void reset() {
        tried = false;
        giveExp = null;
    }
}
