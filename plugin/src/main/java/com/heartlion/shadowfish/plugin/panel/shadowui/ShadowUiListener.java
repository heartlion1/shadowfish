package com.heartlion.shadowfish.plugin.panel.shadowui;

import com.heartlion.shadowfish.plugin.panel.FishPanels;
import com.heartlion.shadowui.event.CustomGuiCloseEvent;
import com.heartlion.shadowui.event.CustomGuiComponentClickEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

/** ShadowUI 的界面事件：只把点击交给 FishPanels，由它再核对界面、物品、权限和钱。 */
public final class ShadowUiListener implements Listener {
    private final FishPanels panels;

    public ShadowUiListener(FishPanels panels) {
        this.panels = panels;
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(CustomGuiComponentClickEvent e) {
        if (panels.owns(e.getGuiName())) {
            panels.click(e.getPlayer(), e.getGuiName(), e.getAction());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onClose(CustomGuiCloseEvent e) {
        if (panels.owns(e.getGuiName())) {
            panels.closed(e.getPlayer(), e.getGuiName());
        }
    }
}
