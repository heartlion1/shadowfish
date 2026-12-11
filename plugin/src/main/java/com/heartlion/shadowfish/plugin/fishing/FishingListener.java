package com.heartlion.shadowfish.plugin.fishing;

import com.heartlion.shadowfish.plugin.ShadowFishPlugin;
import com.heartlion.shadowfish.plugin.fight.FightManager;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/** 钓鱼相关的 Bukkit 事件。 */
public final class FishingListener implements Listener {
    private final ShadowFishPlugin plugin;

    public FishingListener(ShadowFishPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFish(PlayerFishEvent e) {
        Player p = e.getPlayer();
        FightManager fights = plugin.fights();
        if (fights.fighting(p)) {
            // 搏鱼中：右键（不管原版认为是什么状态）一律算收线，原版的收竿 / 抛竿都取消
            e.setCancelled(true);
            fights.reel(p);
            return;
        }
        FishHook hook = e.getHook();
        switch (e.getState()) {
            case FISHING:
                plugin.fishing().onCast(p);
                break;
            case BITE:
                plugin.fishing().onBite(p, hook);
                break;
            case CAUGHT_FISH:
                // 原版掉落一律不要（钓鱼不出战斗材料），鱼钩先留着：要搏鱼就接着用
                e.setCancelled(true);
                e.setExpToDrop(0);
                Entity caught = e.getCaught();
                if (caught != null && caught.getType() == org.bukkit.entity.EntityType.DROPPED_ITEM) {
                    caught.remove();
                }
                plugin.fishing().onCatch(p, hook);
                break;
            default:
                break;
        }
    }

    /** 搏鱼中左键算松线。 */
    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.LEFT_CLICK_AIR && e.getAction() != Action.LEFT_CLICK_BLOCK) {
            return;
        }
        if (e.getHand() == EquipmentSlot.OFF_HAND) {
            return;
        }
        Player p = e.getPlayer();
        if (!plugin.fights().fighting(p)) {
            return;
        }
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (hand == null || hand.getType() != Material.FISHING_ROD) {
            return;
        }
        e.setCancelled(true);
        plugin.fights().release(p);
    }

    /** 搏鱼时的水下实体不受伤害（双保险）。 */
    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (e.getEntity().getScoreboardTags().contains(FightManager.VISUAL_TAG)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPreLogin(AsyncPlayerPreLoginEvent e) {
        if (e.getLoginResult() == AsyncPlayerPreLoginEvent.Result.ALLOWED) {
            plugin.players().preload(e.getUniqueId(), e.getName());
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        plugin.players().join(e.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        plugin.fights().stop(p);
        plugin.fishing().forget(p);
        plugin.quit(p);
        plugin.players().quit(p);
    }
}
