package com.heartlion.shadowfish.plugin.panel;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.HashMap;
import java.util.Map;

/**
 * 面板主题（plugins/ShadowFish/panels/&lt;名字&gt;.json）：用不用贴图、贴图路径前缀、文字颜色。
 * 也负责拼 ShadowUI 组件的 JSON，所有贴图名都从这里出来，资源包里要有对应的 PNG：
 * 背景 &lt;前缀&gt;panel，按钮 btn_宽x高_normal/hover/pressed/disabled，
 * 页签 tab_on / tab_off / tab_hover，输入框 input_宽x高，格子 cell / cell_hover。
 * 只用 Gson 2.2.4 就有的方法。
 */
public final class PanelTheme {
    private final boolean textures;
    private final String prefix;
    private final boolean pixelSnap;
    private final Map<String, String> colors = new HashMap<String, String>();

    private PanelTheme(boolean textures, String prefix, boolean pixelSnap) {
        this.textures = textures;
        this.prefix = prefix;
        this.pixelSnap = pixelSnap;
    }

    public static PanelTheme parse(String json) {
        JsonObject o = new JsonParser().parse(json).getAsJsonObject();
        boolean tex = !o.has("textures") || o.get("textures").getAsBoolean();
        String prefix = o.has("prefix") ? o.get("prefix").getAsString() : "shadowfish/wafu/";
        boolean snap = !o.has("pixelSnap") || o.get("pixelSnap").getAsBoolean();
        PanelTheme t = new PanelTheme(tex, prefix, snap);
        t.colors.put("title", "#FFF4E0");
        t.colors.put("text", "#2A2421");
        t.colors.put("muted", "#6B5A48");
        t.colors.put("price", "#9E2B1B");
        t.colors.put("bid", "#345531");
        t.colors.put("button", "#FFF4E0");
        t.colors.put("buttonHover", "#F6D872");
        t.colors.put("buttonDisabled", "#BFAE86");
        t.colors.put("tab", "#2A2421");
        t.colors.put("tabOn", "#FFF4E0");
        t.colors.put("input", "#2A2421");
        t.colors.put("placeholder", "#8C7A62");
        t.colors.put("textShadow", "false");
        if (o.has("colors") && o.get("colors").isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("colors").entrySet()) {
                t.colors.put(e.getKey(), e.getValue().getAsString());
            }
        }
        return t;
    }

    public boolean textures() {
        return textures;
    }

    public String color(String key) {
        String c = colors.get(key);
        return c == null ? "#FFFFFF" : c;
    }

    public String texture(String name) {
        return prefix + name;
    }

    private boolean bodyShadow() {
        return "true".equalsIgnoreCase(colors.get("textShadow"));
    }

    // ------------------------------------------------------------------ 组件

    public JsonObject root(String id, String background, int w, int h) {
        JsonObject o = new JsonObject();
        o.addProperty("id", id);
        o.addProperty("width", w);
        o.addProperty("height", h);
        if (textures) {
            o.addProperty("background", texture(background));
        }
        o.addProperty("pixelSnap", pixelSnap);
        o.add("components", new JsonArray());
        return o;
    }

    public static void add(JsonObject root, JsonObject component) {
        root.getAsJsonArray("components").add(component);
    }

    private static JsonObject base(String id, String type, int x, int y, int w, int h) {
        JsonObject o = new JsonObject();
        o.addProperty("id", id);
        o.addProperty("type", type);
        o.addProperty("x", x);
        o.addProperty("y", y);
        o.addProperty("width", w);
        o.addProperty("height", h);
        return o;
    }

    /** 标题（漆红底上的米白字，带阴影）。 */
    public JsonObject title(String id, int x, int y, int w, String text) {
        JsonObject o = base(id, "text", x, y, w, 10);
        o.addProperty("text", text);
        o.addProperty("color", color("title"));
        o.addProperty("shadow", true);
        return o;
    }

    /** 正文文字。colorKey 是主题颜色名。 */
    public JsonObject text(String id, int x, int y, int w, String text, String colorKey, String align) {
        JsonObject o = base(id, "text", x, y, w, 10);
        o.addProperty("text", text);
        o.addProperty("color", color(colorKey));
        o.addProperty("shadow", bodyShadow());
        o.addProperty("align", align);
        return o;
    }

    public JsonObject image(String id, int x, int y, int w, int h, String name) {
        JsonObject o = base(id, "image", x, y, w, h);
        if (textures) {
            o.addProperty("texture", texture(name));
        }
        return o;
    }

    public JsonObject button(String id, int x, int y, int w, int h, String text, String action) {
        JsonObject o = base(id, "button", x, y, w, h);
        o.addProperty("text", text);
        click(o, action);
        o.addProperty("textColor", color("button"));
        o.addProperty("hoverTextColor", color("buttonHover"));
        o.addProperty("disabledTextColor", color("buttonDisabled"));
        if (textures) {
            String n = "btn_" + w + "x" + h + "_";
            JsonObject t = new JsonObject();
            t.addProperty("normal", texture(n + "normal"));
            t.addProperty("hover", texture(n + "hover"));
            t.addProperty("pressed", texture(n + "pressed"));
            t.addProperty("disabled", texture(n + "disabled"));
            o.add("textures", t);
        }
        return o;
    }

    /** 左侧分类页签。 */
    public JsonObject tab(String id, int x, int y, int w, int h, String text, String action, boolean on) {
        JsonObject o = base(id, "button", x, y, w, h);
        o.addProperty("text", text);
        click(o, action);
        o.addProperty("textColor", color(on ? "tabOn" : "tab"));
        o.addProperty("hoverTextColor", color(on ? "tabOn" : "price"));
        o.addProperty("textShadow", on);
        if (textures) {
            JsonObject t = new JsonObject();
            t.addProperty("normal", texture(on ? "tab_on" : "tab_off"));
            t.addProperty("hover", texture(on ? "tab_on" : "tab_hover"));
            t.addProperty("pressed", texture("tab_on"));
            t.addProperty("disabled", texture("tab_off"));
            o.add("textures", t);
        }
        return o;
    }

    /**
     * 格子：整格是一个按钮（贴图就是格子底），物品和价格画在它上面（物品、文字没有 click，不挡点击）。
     * 空格子用 enabled=false，显示同一张底图、点不了。
     */
    public JsonObject cell(String id, int x, int y, int w, int h, String action, String normal, String hover) {
        JsonObject o = base(id, "button", x, y, w, h);
        o.addProperty("text", "");
        click(o, action);
        if (textures) {
            JsonObject t = new JsonObject();
            t.addProperty("normal", texture(normal));
            t.addProperty("hover", texture(hover));
            t.addProperty("pressed", texture(hover));
            t.addProperty("disabled", texture(normal));
            o.add("textures", t);
        }
        return o;
    }

    public JsonObject input(String id, int x, int y, int w, int h, String variable, String value, String placeholder,
                            int maxLength, String action, String syncMode) {
        JsonObject o = base(id, "textinput", x, y, w, h);
        o.addProperty("variable", variable);
        o.addProperty("mode", "text");
        o.addProperty("value", value == null ? "" : value);
        o.addProperty("placeholder", placeholder);
        o.addProperty("placeholderColor", color("placeholder"));
        o.addProperty("textColor", color("input"));
        o.addProperty("maxLength", maxLength);
        o.addProperty("syncMode", syncMode);
        o.addProperty("textAlign", "left");
        o.addProperty("verticalAlign", "middle");
        if (action != null) {
            click(o, action);
        }
        if (textures) {
            o.addProperty("drawBackground", false);
            o.addProperty("background", texture("input_" + w + "x" + h));
        }
        return o;
    }

    public static JsonObject slot(String id, int x, int y, JsonObject item, double scale) {
        int size = (int) Math.round(16 * scale);
        JsonObject o = base(id, "slot", x, y, size, size);
        o.add("item", item);
        o.addProperty("scale", scale);
        o.addProperty("tooltip", true);
        o.addProperty("zIndex", 1);
        return o;
    }

    private static void click(JsonObject o, String action) {
        JsonObject c = new JsonObject();
        c.addProperty("action", action);
        o.add("click", c);
    }

    /** 改组件的几个字段（给 PanelState 合并用）。 */
    public static JsonObject patch(String id, Object... kv) {
        JsonObject o = new JsonObject();
        o.addProperty("id", id);
        for (int i = 0; i + 1 < kv.length; i += 2) {
            String k = String.valueOf(kv[i]);
            Object v = kv[i + 1];
            if (v instanceof JsonElement) {
                o.add(k, (JsonElement) v);
            } else if (v instanceof Boolean) {
                o.addProperty(k, (Boolean) v);
            } else if (v instanceof Number) {
                o.addProperty(k, (Number) v);
            } else {
                o.addProperty(k, v == null ? "" : String.valueOf(v));
            }
        }
        return o;
    }
}
