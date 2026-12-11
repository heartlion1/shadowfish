package com.heartlion.shadowfish.plugin.panel;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.HashMap;
import java.util.Map;

/**
 * 记住面板上每个组件现在的完整样子。
 * <p>
 * ShadowUI 1.12.2 客户端收到 update_component 时，内置组件（text、image、slot、button）
 * 除非带 animate，否则会用发来的 JSON 整个重建这个组件，没写的字段（位置、大小、贴图）就丢了。
 * 所以每次更新都先合并到这里记着的完整组件上，再把合并后的整个组件发出去。
 * 只用 Gson 2.2.4 就有的方法。
 */
final class PanelState {
    private final Map<String, JsonObject> components = new HashMap<String, JsonObject>();

    private PanelState() {
    }

    /** 从打开时发出去的整个界面 JSON 建立。 */
    static PanelState of(JsonObject gui) {
        PanelState state = new PanelState();
        if (gui.has("components") && gui.get("components").isJsonArray()) {
            state.collect(gui.getAsJsonArray("components"));
        }
        return state;
    }

    private void collect(JsonArray list) {
        for (JsonElement e : list) {
            if (!e.isJsonObject()) {
                continue;
            }
            JsonObject c = e.getAsJsonObject();
            if (c.has("id") && c.get("id").isJsonPrimitive()) {
                components.put(c.get("id").getAsString(), copy(c));
            }
            for (String key : new String[]{"components", "children"}) {
                if (c.has(key) && c.get(key).isJsonArray()) {
                    collect(c.getAsJsonArray(key));
                }
            }
        }
    }

    boolean has(String id) {
        return components.containsKey(id);
    }

    /**
     * 把更新里的字段合并进记着的组件，返回要发出去的完整组件（一份拷贝）。
     * 组件不在面板上时返回 null。
     */
    JsonObject apply(JsonObject update) {
        if (update == null || !update.has("id")) {
            return null;
        }
        JsonObject current = components.get(update.get("id").getAsString());
        if (current == null) {
            return null;
        }
        for (Map.Entry<String, JsonElement> entry : update.entrySet()) {
            current.add(entry.getKey(), copyElement(entry.getValue()));
        }
        return copy(current);
    }

    private static JsonObject copy(JsonObject o) {
        return new JsonParser().parse(o.toString()).getAsJsonObject();
    }

    private static JsonElement copyElement(JsonElement e) {
        return new JsonParser().parse(e.toString());
    }
}
