package com.heartlion.shadowui.api;

import com.google.gson.JsonObject;
import java.util.Collection;
import org.bukkit.entity.Player;

/** 编译桩：签名照 ShadowUI v1.1 发布的 jar（javap）核对过，没有实现。 */
public final class DeclarativeHudAPI {
    private DeclarativeHudAPI() {
    }

    public static boolean sync(Player player, Collection<JsonObject> huds) {
        throw new UnsupportedOperationException("stub");
    }

    public static boolean upsert(Player player, JsonObject hud) {
        throw new UnsupportedOperationException("stub");
    }

    public static boolean animate(Player player, String hudId, String componentId, JsonObject animation) {
        throw new UnsupportedOperationException("stub");
    }

    public static boolean updateComponent(Player player, String hudId, JsonObject component) {
        throw new UnsupportedOperationException("stub");
    }

    public static boolean removeComponent(Player player, String hudId, String componentId) {
        throw new UnsupportedOperationException("stub");
    }

    public static boolean remove(Player player, String hudId) {
        throw new UnsupportedOperationException("stub");
    }

    public static boolean clear(Player player) {
        throw new UnsupportedOperationException("stub");
    }
}
