package me.clip.placeholderapi;

import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/** 编译桩，没有实现。 */
public abstract class PlaceholderHook {
    public String onRequest(OfflinePlayer player, String params) {
        throw new UnsupportedOperationException("stub");
    }

    public String onPlaceholderRequest(Player player, String params) {
        throw new UnsupportedOperationException("stub");
    }
}
