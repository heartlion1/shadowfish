package com.heartlion.shadowui.api;

import java.util.Set;
import org.bukkit.entity.Player;

/** 编译桩：签名照 ShadowUI v1.1 发布的 jar（javap）核对过，没有实现。 */
public final class ClientModuleAPI {
    public static final String FEATURE_CUSTOMUI_COMPONENTS = "customui_components";
    public static final String FEATURE_DECLARATIVE_HUD = "declarative_hud";

    private ClientModuleAPI() {
    }

    public static boolean hasHandshake(Player player) {
        throw new UnsupportedOperationException("stub");
    }

    public static boolean supports(Player player, String feature) {
        throw new UnsupportedOperationException("stub");
    }

    public static Set<String> featureFlags(Player player) {
        throw new UnsupportedOperationException("stub");
    }
}
