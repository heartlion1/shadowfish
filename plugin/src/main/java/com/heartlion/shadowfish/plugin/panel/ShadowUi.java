package com.heartlion.shadowfish.plugin.panel;

import com.google.gson.JsonObject;
import org.bukkit.entity.Player;

/** 用到的 ShadowUI 自定义界面能力。真正调用 ShadowUI 的只有 shadowui.ShadowUiApi，没装 ShadowUI 时不会加载它。 */
public interface ShadowUi {
    boolean canShowPanel(Player player);

    void open(Player player, JsonObject gui);

    void update(Player player, String guiName, JsonObject component);

    void close(Player player, String guiName);
}
