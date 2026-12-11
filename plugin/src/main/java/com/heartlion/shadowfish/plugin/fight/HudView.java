package com.heartlion.shadowfish.plugin.fight;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.heartlion.shadowfish.core.logic.Sizes;
import com.heartlion.shadowfish.core.text.Template;
import com.heartlion.shadowfish.plugin.Lang;

/**
 * 装了 ShadowUI（支持声明式 HUD）的玩家：快捷栏上方一块和风像素小面板，显示鱼名、距离（鱼的小图标在轨道上移动）、
 * 张力条（绿 / 黄 / 红）、鱼力条和提示。声明式 HUD 只能显示、不能点，操作还是右键收线、左键松线。
 * <p>
 * 每次刷新都整块 upsert（v1.1 客户端对内置组件的局部更新会重建组件，整块发最稳）。只在内容变了时发，最多每 0.1 秒一次。
 * 主题不用贴图（plain）时，条用文字画。
 */
public final class HudView implements FightView {
    public static final String FIGHT_ID = "shadowfish_fight";
    public static final String BITE_ID = "shadowfish_bite";
    static final int W = 200;
    static final int H = 54;
    static final int TRACK_X = 40;
    static final int TRACK_W = 152;

    private final ShadowHud hud;
    private final Lang lang;
    private final boolean textures;
    private final String prefix;
    private final String textColor;
    private final FightView fallback;
    private String last;
    private boolean failed;

    public HudView(ShadowHud hud, Lang lang, boolean textures, String prefix, String textColor, FightView fallback) {
        this.hud = hud;
        this.lang = lang;
        this.textures = textures;
        this.prefix = prefix;
        this.textColor = textColor;
        this.fallback = fallback;
    }

    @Override
    public void start(FightSession s) {
        update(s);
    }

    @Override
    public void update(FightSession s) {
        if (failed) {
            fallback.update(s);
            return;
        }
        JsonObject json = build(s);
        String text = json.toString();
        if (text.equals(last)) {
            return;
        }
        last = text;
        if (!hud.upsert(s.player, json)) {
            // 客户端不收（比如中途关了 HUD 功能）：这场改用 actionbar / bossbar
            failed = true;
            fallback.start(s);
        }
    }

    @Override
    public void end(FightSession s) {
        if (failed) {
            fallback.end(s);
        }
        if (s.player.isOnline()) {
            hud.remove(s.player, FIGHT_ID);
        }
    }

    JsonObject build(FightSession s) {
        JsonObject root = new JsonObject();
        root.addProperty("id", FIGHT_ID);
        root.addProperty("anchor", "bottom_center");
        root.addProperty("x", 0);
        root.addProperty("y", -56);
        root.addProperty("width", W);
        root.addProperty("height", H);
        root.addProperty("scale", 1.0);
        JsonArray c = new JsonArray();
        if (textures) {
            c.add(image("bg", 0, 0, W, H, "hud_panel", 0));
        }
        c.add(text("name", 8, 5, 110, Template.color(s.entry.name), "left", true));
        c.add(text("hint", 104, 5, 90, hintText(s), "right", true));
        c.add(text("l_dist", 8, 18, 30, lang.get("Shadow.Hud_Distance"), "left", false));
        c.add(text("l_ten", 8, 30, 30, lang.get("Shadow.Hud_Tension"), "left", false));
        c.add(text("l_pow", 8, 42, 30, lang.get("Shadow.Hud_Power"), "left", false));
        double far = s.sim.distance() / Math.max(1, s.sim.startDistance() * 2.5);
        double tension = s.sim.tensionRatio();
        double power = s.sim.powerRatio();
        if (textures) {
            c.add(image("track", TRACK_X, 19, TRACK_W, 7, "hud_track", 1));
            int fx = TRACK_X + (int) Math.round(Math.min(1, far) * (TRACK_W - 12));
            c.add(image("fish", fx, 17, 12, 10, s.sim.pulling() ? "hud_fish_pull" : "hud_fish", 2));
            c.add(text("dist", TRACK_X, 18, TRACK_W - 4, Sizes.money(Sizes.round(s.sim.distance(), 1)) + "m",
                    "right", false));
            c.add(image("ten_bg", TRACK_X, 31, TRACK_W, 7, "hud_bar_bg", 1));
            int tw = (int) Math.round(tension * (TRACK_W - 2));
            if (tw > 0) {
                String fill = tension > 0.85 ? "hud_fill_danger" : tension > 0.6 ? "hud_fill_warn" : "hud_fill_ok";
                c.add(image("ten", TRACK_X + 1, 32, tw, 5, fill, 2));
            }
            c.add(image("pow_bg", TRACK_X, 43, TRACK_W, 7, "hud_bar_bg", 1));
            int pw = (int) Math.round(power * (TRACK_W - 2));
            if (pw > 0) {
                c.add(image("pow", TRACK_X + 1, 44, pw, 5, "hud_fill_power", 2));
            }
        } else {
            c.add(text("dist", TRACK_X, 18, TRACK_W, track(far) + " §f"
                    + Sizes.money(Sizes.round(s.sim.distance(), 1)) + "m", "left", true));
            c.add(text("ten", TRACK_X, 30, TRACK_W, bar(tension, true), "left", true));
            c.add(text("pow", TRACK_X, 42, TRACK_W, bar(power, false), "left", true));
        }
        root.add("components", c);
        return root;
    }

    private String hintText(FightSession s) {
        if ("turn".equals(s.hint)) {
            return lang.get("Shadow.Hud_Hint_Turn");
        }
        return s.sim.pulling() ? lang.get("Shadow.Hud_Hint_Pull") : lang.get("Shadow.Hud_Hint_Rest");
    }

    private static String track(double far) {
        int n = 20;
        int at = (int) Math.round(Math.min(1, far) * (n - 1));
        StringBuilder sb = new StringBuilder("§8");
        for (int i = 0; i < n; i++) {
            sb.append(i == at ? "§b><>§8" : "-");
        }
        return sb.toString();
    }

    private static String bar(double ratio, boolean tension) {
        int n = 30;
        int filled = (int) Math.round(Math.max(0, Math.min(1, ratio)) * n);
        String color = !tension ? "§d" : ratio > 0.85 ? "§c" : ratio > 0.6 ? "§e" : "§a";
        StringBuilder sb = new StringBuilder(color);
        for (int i = 0; i < n; i++) {
            if (i == filled) {
                sb.append("§8");
            }
            sb.append('|');
        }
        return sb.toString();
    }

    private JsonObject image(String id, int x, int y, int w, int h, String tex, int z) {
        JsonObject o = new JsonObject();
        o.addProperty("id", id);
        o.addProperty("type", "image");
        o.addProperty("x", x);
        o.addProperty("y", y);
        o.addProperty("width", w);
        o.addProperty("height", h);
        o.addProperty("texture", prefix + tex);
        o.addProperty("zIndex", z);
        return o;
    }

    private JsonObject text(String id, int x, int y, int w, String text, String align, boolean shadow) {
        JsonObject o = new JsonObject();
        o.addProperty("id", id);
        o.addProperty("type", "text");
        o.addProperty("x", x);
        o.addProperty("y", y);
        o.addProperty("width", w);
        o.addProperty("height", 10);
        o.addProperty("text", text);
        o.addProperty("color", textures ? textColor : "#FFFFFF");
        o.addProperty("shadow", shadow || !textures);
        o.addProperty("align", align);
        o.addProperty("zIndex", 3);
        return o;
    }

    /** 咬钩提示（屏幕中间偏下，1.5 秒后由调用方移除）。 */
    public static JsonObject bite(Lang lang, boolean textures, String prefix, String textColor) {
        JsonObject root = new JsonObject();
        root.addProperty("id", BITE_ID);
        root.addProperty("anchor", "center");
        root.addProperty("x", 0);
        root.addProperty("y", 28);
        root.addProperty("width", 120);
        root.addProperty("height", 30);
        root.addProperty("scale", 1.0);
        JsonArray c = new JsonArray();
        if (textures) {
            JsonObject bg = new JsonObject();
            bg.addProperty("id", "bg");
            bg.addProperty("type", "image");
            bg.addProperty("x", 0);
            bg.addProperty("y", 0);
            bg.addProperty("width", 120);
            bg.addProperty("height", 30);
            bg.addProperty("texture", prefix + "hud_bite");
            c.add(bg);
        }
        c.add(line("t", 5, lang.get("Shadow.Hud_Bite"), textures ? "#9E2B1B" : "#FFD24A"));
        c.add(line("s", 17, lang.get("Shadow.Hud_Bite_Sub"), textures ? textColor : "#FFFFFF"));
        root.add("components", c);
        return root;
    }

    private static JsonObject line(String id, int y, String text, String color) {
        JsonObject o = new JsonObject();
        o.addProperty("id", id);
        o.addProperty("type", "text");
        o.addProperty("x", 0);
        o.addProperty("y", y);
        o.addProperty("width", 120);
        o.addProperty("height", 10);
        o.addProperty("text", text);
        o.addProperty("color", color);
        o.addProperty("shadow", false);
        o.addProperty("align", "center");
        o.addProperty("zIndex", 2);
        return o;
    }
}
