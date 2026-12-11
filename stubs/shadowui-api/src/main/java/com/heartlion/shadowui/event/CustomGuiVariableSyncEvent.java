package com.heartlion.shadowui.event;

import com.google.gson.JsonObject;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/** 编译桩：签名照 ShadowUI v1.1 发布的 jar（javap）核对过，没有实现。 */
public class CustomGuiVariableSyncEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    public Player getPlayer() {
        throw new UnsupportedOperationException("stub");
    }

    public com.heartlion.shadowui.api.CustomGuiInstance getInstance() {
        throw new UnsupportedOperationException("stub");
    }

    public JsonObject getVariables() {
        throw new UnsupportedOperationException("stub");
    }
}
