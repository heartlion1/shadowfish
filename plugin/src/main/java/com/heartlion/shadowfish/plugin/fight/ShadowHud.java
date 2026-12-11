package com.heartlion.shadowfish.plugin.fight;

import com.google.gson.JsonObject;
import org.bukkit.entity.Player;

/** 用到的 ShadowUI 声明式 HUD 能力。真正调用 ShadowUI 的只有 panel.shadowui.ShadowHudApi。 */
public interface ShadowHud {
    /** 客户端装了 ShadowUI 并支持声明式 HUD。 */
    boolean supports(Player p);

    boolean upsert(Player p, JsonObject hud);

    void remove(Player p, String id);
}
