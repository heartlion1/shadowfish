package com.heartlion.shadowfish.plugin.fight;

import com.heartlion.shadowfish.core.config.FishSettings;
import com.heartlion.shadowfish.core.logic.Sizes;
import com.heartlion.shadowfish.plugin.Lang;
import java.util.Locale;
import java.util.Map;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;

/**
 * 没装 ShadowUI 的玩家：按 Fishing.Information_Type 用 actionbar 或 bossbar 显示距离、张力、鱼力。
 * 格式用 config 里的 Format_Distance / Format_Tension / Format_Power / Format_Name。
 */
public final class TextView implements FightView {
    private final FishSettings settings;
    private final Lang lang;
    private BossBar bar;

    public TextView(FishSettings settings, Lang lang) {
        this.settings = settings;
        this.lang = lang;
    }

    @Override
    public void start(FightSession s) {
        if (settings.infoType == FishSettings.InfoType.BOSSBAR) {
            BarColor color;
            BarStyle style;
            try {
                color = BarColor.valueOf(settings.bossBarColor.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                color = BarColor.BLUE;
            }
            try {
                style = BarStyle.valueOf(settings.bossBarStyle.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                style = BarStyle.SOLID;
            }
            bar = Bukkit.createBossBar("", color, style);
            bar.addPlayer(s.player);
        }
        update(s);
    }

    /** 文字进度条：20 格。 */
    String bar(double ratio, boolean danger) {
        int n = 20;
        int filled = (int) Math.round(Math.max(0, Math.min(1, ratio)) * n);
        String full = lang.get(danger ? (ratio > 0.85 ? "Shadow.Bar_Danger" : ratio > 0.6 ? "Shadow.Bar_Warn"
                : "Shadow.Bar_Full") : "Shadow.Bar_Full");
        String empty = lang.get("Shadow.Bar_Empty");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) {
            sb.append(i < filled ? full : empty);
        }
        return sb.toString();
    }

    String line(FightSession s) {
        Map<String, String> v = Lang.vars("fish", s.entry.name, "distance",
                Sizes.money(Sizes.round(s.sim.distance(), 1)),
                "tension", String.valueOf(Math.round(s.sim.tensionRatio() * 100)),
                "power", String.valueOf(Math.round(s.sim.powerRatio() * 100)),
                "tension_bar", bar(s.sim.tensionRatio(), true), "power_bar", bar(s.sim.powerRatio(), true));
        StringBuilder sb = new StringBuilder();
        if (settings.showFishName) {
            sb.append(lang.format(fmt("Name", "&b{fish}"), v)).append("  ");
        }
        sb.append(lang.format(fmt("Distance", "&f距离 &e{distance}m"), v)).append("  ");
        sb.append(lang.format(fmt("Tension", "&f张力 {tension_bar}"), v)).append("  ");
        sb.append(lang.format(fmt("Power", "&f鱼力 {power_bar}"), v));
        String hint = hintText(s);
        if (!hint.isEmpty()) {
            sb.append("  ").append(hint);
        }
        return sb.toString();
    }

    private String fmt(String key, String def) {
        String f = settings.formats.get(key);
        return f == null ? def : f;
    }

    String hintText(FightSession s) {
        if ("turn".equals(s.hint)) {
            return lang.get("Shadow.Hud_Hint_Turn");
        }
        return s.sim.pulling() ? lang.get("Shadow.Hud_Hint_Pull") : lang.get("Shadow.Hud_Hint_Rest");
    }

    @Override
    public void update(FightSession s) {
        if (settings.infoType == FishSettings.InfoType.NONE) {
            return;
        }
        String text = line(s);
        if (bar != null) {
            bar.setTitle(text);
            bar.setProgress(Math.max(0, Math.min(1, s.sim.progress())));
        } else {
            s.player.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacyText(text));
        }
    }

    @Override
    public void end(FightSession s) {
        if (bar != null) {
            bar.removeAll();
            bar = null;
        } else if (settings.infoType == FishSettings.InfoType.ACTIONBAR && s.player.isOnline()) {
            s.player.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacyText(" "));
        }
    }
}
