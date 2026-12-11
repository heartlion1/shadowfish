package com.heartlion.shadowfish.plugin.hook;

import java.util.function.BiFunction;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/**
 * PlaceholderAPI 变量。同时注册 %dreamfish_…% 和 %shadowfish_…%，原来写在计分板、BetonQuest 里的 DreamFish 变量照样能用。
 * 只有服务器上装了 PlaceholderAPI 才会加载这个类。
 */
public final class PapiExpansion extends PlaceholderExpansion {
    private final String id;
    private final String version;
    private final BiFunction<OfflinePlayer, String, String> resolver;

    public PapiExpansion(String id, String version, BiFunction<OfflinePlayer, String, String> resolver) {
        this.id = id;
        this.version = version;
        this.resolver = resolver;
    }

    @Override
    public String getIdentifier() {
        return id;
    }

    @Override
    public String getAuthor() {
        return "heartlion";
    }

    @Override
    public String getVersion() {
        return version;
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public boolean canRegister() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, String params) {
        return resolver.apply(player, params);
    }

    @Override
    public String onPlaceholderRequest(Player player, String params) {
        return resolver.apply(player, params);
    }

    /** 两个名字都注册。 */
    public static void registerAll(String version, BiFunction<OfflinePlayer, String, String> resolver) {
        new PapiExpansion("dreamfish", version, resolver).register();
        new PapiExpansion("shadowfish", version, resolver).register();
    }

    /** 防挂机用：取某个变量的值。 */
    public static String apply(Player p, String text) {
        return me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(p, text);
    }
}
