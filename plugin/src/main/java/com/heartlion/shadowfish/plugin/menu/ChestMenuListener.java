package com.heartlion.shadowfish.plugin.menu;

import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

/** 箱子界面里的点击和拖动全部取消，再按格子执行动作。 */
public final class ChestMenuListener implements Listener {
    private final Logger log;

    public ChestMenuListener(Logger log) {
        this.log = log;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof ChestMenu)) {
            return;
        }
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player) || e.getClickedInventory() == null
                || !(e.getClickedInventory().getHolder() instanceof ChestMenu)) {
            return;
        }
        try {
            ((ChestMenu) e.getInventory().getHolder()).click(e.getRawSlot(), e.getClick());
        } catch (RuntimeException ex) {
            log.log(Level.WARNING, "处理钓鱼菜单点击出错", ex);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof ChestMenu) {
            e.setCancelled(true);
        }
    }
}
