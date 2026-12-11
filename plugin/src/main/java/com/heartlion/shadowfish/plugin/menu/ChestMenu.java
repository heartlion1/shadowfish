package com.heartlion.shadowfish.plugin.menu;

import java.util.HashMap;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/** 一个箱子界面：格子 → 点击动作。所有点击都会被取消，物品拿不出来。 */
public final class ChestMenu implements InventoryHolder {
    /** 点击动作。 */
    public interface Action {
        void run(ClickType click);
    }

    private final Inventory inv;
    private final Map<Integer, Action> actions = new HashMap<Integer, Action>();

    public ChestMenu(int rows, String title) {
        String t = title.length() > 32 ? title.substring(0, 32) : title;
        this.inv = Bukkit.createInventory(this, rows * 9, t);
    }

    public void set(int slot, ItemStack item, Action action) {
        inv.setItem(slot, item);
        if (action != null) {
            actions.put(slot, action);
        } else {
            actions.remove(slot);
        }
    }

    void click(int slot, ClickType type) {
        Action a = actions.get(slot);
        if (a != null) {
            a.run(type);
        }
    }

    @Override
    public Inventory getInventory() {
        return inv;
    }
}
