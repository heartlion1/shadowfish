package com.heartlion.shadowui.event;

import com.google.gson.JsonObject;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/** 编译桩：签名照 ShadowUI v1.1 发布的 jar（javap）核对过，没有实现。 */
public class CustomGuiComponentClickEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    @Override
    public boolean isCancelled() {
        throw new UnsupportedOperationException("stub");
    }

    @Override
    public void setCancelled(boolean cancelled) {
        throw new UnsupportedOperationException("stub");
    }

    public Player getPlayer() {
        throw new UnsupportedOperationException("stub");
    }

    public String getGuiName() {
        throw new UnsupportedOperationException("stub");
    }

    public String getComponentId() {
        throw new UnsupportedOperationException("stub");
    }

    public String getAction() {
        throw new UnsupportedOperationException("stub");
    }

    public JsonObject getVariables() {
        throw new UnsupportedOperationException("stub");
    }
}
