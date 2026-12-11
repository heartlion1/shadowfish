package com.heartlion.shadowfish.plugin.panel.shadowui;

import com.google.gson.JsonObject;
import com.heartlion.shadowfish.plugin.fight.ShadowHud;
import com.heartlion.shadowfish.plugin.panel.ShadowUi;
import com.heartlion.shadowui.api.ClientModuleAPI;
import com.heartlion.shadowui.api.CustomGuiAPI;
import com.heartlion.shadowui.api.DeclarativeHudAPI;
import org.bukkit.entity.Player;

/**
 * 直接调用 ShadowUI v1.1 的 Bukkit API：自定义界面（菜单面板）和声明式 HUD（搏鱼 HUD）。
 * 只有确认服务器上有 ShadowUIPlugin 后才会加载这个类。
 */
public final class ShadowUiApi implements ShadowUi, ShadowHud {
    /** ClientModuleAPI.FEATURE_CUSTOMUI_COMPONENTS。 */
    public static final String FEATURE_GUI = "customui_components";
    /** ClientModuleAPI.FEATURE_DECLARATIVE_HUD。 */
    public static final String FEATURE_HUD = "declarative_hud";

    @Override
    public boolean canShowPanel(Player player) {
        return ClientModuleAPI.hasHandshake(player) && ClientModuleAPI.supports(player, FEATURE_GUI);
    }

    @Override
    public void open(Player player, JsonObject gui) {
        CustomGuiAPI.openGui(player, gui);
    }

    @Override
    public void update(Player player, String guiName, JsonObject component) {
        CustomGuiAPI.updateComponent(player, guiName, component);
    }

    @Override
    public void close(Player player, String guiName) {
        CustomGuiAPI.closeGui(player, guiName);
    }

    @Override
    public boolean supports(Player p) {
        return ClientModuleAPI.hasHandshake(p) && ClientModuleAPI.supports(p, FEATURE_HUD);
    }

    @Override
    public boolean upsert(Player p, JsonObject hud) {
        return DeclarativeHudAPI.upsert(p, hud);
    }

    @Override
    public void remove(Player p, String id) {
        DeclarativeHudAPI.remove(p, id);
    }
}
