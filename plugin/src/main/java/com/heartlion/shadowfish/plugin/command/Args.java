package com.heartlion.shadowfish.plugin.command;

import com.heartlion.shadowfish.core.model.BaitEntry;
import com.heartlion.shadowfish.core.model.FishEntry;
import com.heartlion.shadowfish.plugin.Registry;
import com.heartlion.shadowfish.plugin.fishing.FishingService;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/** 指令里共用的小工具：按 id 或去色名字找鱼/饵，补全。 */
final class Args {
    private Args() {
    }

    static BaitEntry bait(Registry reg, String s) {
        if (s == null) {
            return null;
        }
        BaitEntry b = reg.baits.get(s);
        if (b != null) {
            return b;
        }
        for (BaitEntry e : reg.baits.values()) {
            if (e.id.equalsIgnoreCase(s) || FishingService.strip(e.name).equalsIgnoreCase(s)) {
                return e;
            }
        }
        return null;
    }

    static FishEntry fish(Registry reg, String s) {
        if (s == null) {
            return null;
        }
        FishEntry f = reg.fish.get(s);
        if (f != null) {
            return f;
        }
        for (FishEntry e : reg.fish.values()) {
            if (e.id.equalsIgnoreCase(s) || FishingService.strip(e.name).equalsIgnoreCase(s)) {
                return e;
            }
        }
        return null;
    }

    static Integer integer(String s) {
        try {
            return Integer.valueOf(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static Double number(String s) {
        try {
            double d = Double.parseDouble(s.trim());
            return Double.isNaN(d) || Double.isInfinite(d) ? null : d;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 在线玩家，或者在本服玩过的离线玩家。 */
    @SuppressWarnings("deprecation")
    static OfflinePlayer offline(String name) {
        Player p = Bukkit.getPlayerExact(name);
        if (p != null) {
            return p;
        }
        OfflinePlayer op = Bukkit.getOfflinePlayer(name);
        return op != null && (op.hasPlayedBefore() || op.isOnline()) ? op : null;
    }

    static List<String> match(String prefix, Collection<String> options) {
        List<String> out = new ArrayList<String>();
        String low = prefix.toLowerCase(Locale.ROOT);
        for (String o : options) {
            if (o.toLowerCase(Locale.ROOT).startsWith(low)) {
                out.add(o);
            }
        }
        return out;
    }

    static List<String> players(String prefix) {
        List<String> names = new ArrayList<String>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            names.add(p.getName());
        }
        return match(prefix, names);
    }
}
