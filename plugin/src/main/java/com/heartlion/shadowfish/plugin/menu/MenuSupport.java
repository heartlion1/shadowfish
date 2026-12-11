package com.heartlion.shadowfish.plugin.menu;

import com.heartlion.shadowfish.core.logic.LevelCurve;
import com.heartlion.shadowfish.core.logic.Sizes;
import com.heartlion.shadowfish.core.model.BaitEntry;
import com.heartlion.shadowfish.core.model.FishEntry;
import com.heartlion.shadowfish.core.storage.PlayerData;
import com.heartlion.shadowfish.plugin.Items;
import com.heartlion.shadowfish.plugin.Registry;
import com.heartlion.shadowfish.plugin.ShadowFishPlugin;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** 箱子界面和 ShadowUI 面板共用的数据：页面权限、各页的列表和文字。 */
public final class MenuSupport {
    private final ShadowFishPlugin plugin;

    public MenuSupport(ShadowFishPlugin plugin) {
        this.plugin = plugin;
    }

    private Registry reg() {
        return plugin.registry();
    }

    /** 这页能不能开；不能时返回文案键。 */
    public String problem(Player p, Page page) {
        Boolean on = reg().settings.menuEnabled.get(page.key);
        if (on != null && !on) {
            return "Permission.Menu_Disabled";
        }
        String perm = reg().settings.menuPermission.get(page.key);
        if (perm != null && !perm.isEmpty() && !p.hasPermission(perm)) {
            return "Permission.No_Permission";
        }
        return null;
    }

    public List<Page> visible(Player p) {
        List<Page> list = new ArrayList<Page>();
        for (Page pg : Page.values()) {
            if (problem(p, pg) == null) {
                list.add(pg);
            }
        }
        return list;
    }

    public Object[] playerVars(Player p, PlayerData d) {
        int level = d == null ? 1 : d.level;
        double exp = d == null ? 0 : d.exp;
        double need = reg().curve.need(level);
        com.heartlion.shadowfish.core.config.FishSettings s = reg().settings;
        String bait = "无";
        if (d != null && d.hookedBait != null) {
            BaitEntry b = reg().baits.get(d.hookedBait);
            bait = b == null ? d.hookedBait : b.name;
        }
        return new Object[]{"player", p.getName(), "level", level, "max_level", s.maxLevel,
            "exp", Sizes.money(Sizes.round(exp, 1)), "need", need <= 0 ? "MAX" : Sizes.money(need),
            "total", d == null ? 0 : d.totalCaught,
            "species", d == null ? 0 : plugin.fishing().species(d), "species_total", reg().speciesTotal(),
            "bait", bait,
            "efficiency", Sizes.money(Sizes.round(LevelCurve.bonus(level, s.maxBonusEfficiency,
                    s.levelBonusEfficiency), 1)),
            "endurance", Sizes.money(Sizes.round(LevelCurve.bonus(level, s.maxBonusEndurance,
                    s.levelBonusEndurance), 1)),
            "speed", Sizes.money(Sizes.round(LevelCurve.bonus(level, s.maxBonusSpeed, s.levelBonusSpeed), 1)),
            "currency", s.currency};
    }

    /** 经验条进度 0..1。 */
    public double expRatio(PlayerData d) {
        if (d == null) {
            return 0;
        }
        double need = reg().curve.need(d.level);
        return need <= 0 ? 1 : Math.max(0, Math.min(1, d.exp / need));
    }

    /** 图鉴的条目（鱼在前、杂物在后，按配置顺序）。 */
    public List<FishEntry> dex() {
        List<FishEntry> list = new ArrayList<FishEntry>();
        List<FishEntry> junk = new ArrayList<FishEntry>();
        for (FishEntry f : reg().fish.values()) {
            (f.junk ? junk : list).add(f);
        }
        list.addAll(junk);
        return list;
    }

    public ItemStack dexIcon(FishEntry f) {
        return Items.fish(f, 0, 0, 1, plugin.lang(), reg().settings.currency);
    }

    /** 图鉴里一条的说明（钓到过 / 没钓到过）。 */
    public List<String> dexLore(FishEntry f, PlayerData d) {
        PlayerData.Catch c = d == null ? null : d.catches.get(f.id);
        if (c == null || c.count <= 0) {
            return plugin.lang().list("Menu.Locked_Lore", "baits", reg().baitNames(f), "level",
                    Math.max(1, f.requirement.level));
        }
        return plugin.lang().list("Menu.Caught_Lore", "count", c.count, "first",
                new SimpleDateFormat("yyyy-MM-dd").format(new Date(c.first)), "baits", reg().baitNames(f));
    }

    public boolean caught(FishEntry f, PlayerData d) {
        return d != null && d.count(f.id) > 0;
    }

    /** 背包里的饵（按种类汇总，有回收价的）。 */
    public Map<BaitEntry, Integer> baitsInInventory(Player p) {
        Map<BaitEntry, Integer> m = new LinkedHashMap<BaitEntry, Integer>();
        for (ItemStack it : p.getInventory().getStorageContents()) {
            BaitEntry b = Items.baitOf(it, reg());
            if (b == null || plugin.sell().sellPrice(b) <= 0) {
                continue;
            }
            Integer old = m.get(b);
            m.put(b, old == null ? it.getAmount() : old + it.getAmount());
        }
        return m;
    }

    public String money(double v) {
        return Sizes.money(v);
    }
}
