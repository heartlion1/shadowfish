package com.heartlion.shadowui.api;

import com.google.gson.JsonObject;
import org.bukkit.entity.Player;

/** 编译桩：签名照 ShadowUI v1.1 发布的 jar（javap）核对过，没有实现。 */
public final class CustomGuiAPI {
    private CustomGuiAPI() {
    }

    public static void openGui(Player player, JsonObject guiConfig) {
        throw new UnsupportedOperationException("stub");
    }

    public static void openGuiWithPlaceholders(Player player, JsonObject guiConfig) {
        throw new UnsupportedOperationException("stub");
    }

    public static void closeGui(Player player, String guiName) {
        throw new UnsupportedOperationException("stub");
    }

    public static void updateComponent(Player player, String guiName, JsonObject componentConfig) {
        throw new UnsupportedOperationException("stub");
    }

    public static String getGuiName(JsonObject guiConfig) {
        throw new UnsupportedOperationException("stub");
    }
}
