package com.heartlion.shadowfish.plugin.fishing;

import com.heartlion.shadowfish.core.config.FishSettings;
import com.heartlion.shadowfish.core.logic.Sizes;
import com.heartlion.shadowfish.core.model.BaitEntry;
import com.heartlion.shadowfish.core.model.FishEntry;
import com.heartlion.shadowfish.plugin.Items;
import com.heartlion.shadowfish.plugin.Registry;
import com.heartlion.shadowfish.plugin.ShadowFishPlugin;
import java.io.File;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * 卖鱼、买饵、卖饵。
 * <ul>
 *   <li>卖鱼：先把鱼从背包拿走，再加钱（默认 Shadow.Economy = vault 走 Vault；写 command 时执行 Sell_Command 模板）；
 *       Vault 加钱失败会把鱼退回。每笔写一行到 logs/sales-日期.log。</li>
 *   <li>买饵、卖饵：要 Vault（GemsEconomy 之类注册到 Vault 也行）。卖饵回收价 = Price × Bait_Sell_Ratio。</li>
 * </ul>
 */
public final class SellService {
    /** 背包里同一种鱼的汇总。 */
    public static final class Stack {
        public final FishEntry entry;
        public int amount;

        Stack(FishEntry entry) {
            this.entry = entry;
        }
    }

    private final ShadowFishPlugin plugin;

    public SellService(ShadowFishPlugin plugin) {
        this.plugin = plugin;
    }

    private Registry reg() {
        return plugin.registry();
    }

    private FishSettings s() {
        return reg().settings;
    }

    /** 背包里能卖的鱼（按条目汇总，价格 > 0 的才算）。 */
    public Map<String, Stack> fishInInventory(Player p) {
        Map<String, Stack> m = new LinkedHashMap<String, Stack>();
        for (ItemStack it : p.getInventory().getStorageContents()) {
            FishEntry f = Items.fishOf(it, reg());
            if (f == null || f.price <= 0) {
                continue;
            }
            Stack st = m.get(f.id);
            if (st == null) {
                st = new Stack(f);
                m.put(f.id, st);
            }
            st.amount += it.getAmount();
        }
        return m;
    }

    public double amount(double price, int count) {
        return Sizes.sellAmount(price, count, s().rounding, s().roundingDigits);
    }

    /** 卖掉背包里的鱼。onlyId 为 null 时卖全部。返回卖掉的条数。 */
    public int sellFish(Player p, String onlyId) {
        if (!s().sellByCommand() && !plugin.vault().ready()) {
            plugin.lang().send(p, "Menu.No_Economy");
            return 0;
        }
        List<ItemStack> taken = new ArrayList<ItemStack>();
        ItemStack[] contents = p.getInventory().getStorageContents();
        double raw = 0;
        int count = 0;
        Map<String, Integer> byEntry = new LinkedHashMap<String, Integer>();
        for (int i = 0; i < contents.length; i++) {
            FishEntry f = Items.fishOf(contents[i], reg());
            if (f == null || f.price <= 0 || (onlyId != null && !onlyId.equals(f.id))) {
                continue;
            }
            int n = contents[i].getAmount();
            raw += f.price * n;
            count += n;
            Integer old = byEntry.get(f.id);
            byEntry.put(f.id, old == null ? n : old + n);
            taken.add(contents[i]);
            contents[i] = null;
        }
        if (count == 0) {
            plugin.lang().send(p, "Menu.Nothing_To_Sell");
            return 0;
        }
        double total = Sizes.sellAmount(raw, 1, s().rounding, s().roundingDigits);
        p.getInventory().setStorageContents(contents);
        if (!pay(p, total)) {
            for (ItemStack it : taken) {
                for (ItemStack left : p.getInventory().addItem(it).values()) {
                    p.getWorld().dropItem(p.getLocation(), left);
                }
            }
            plugin.lang().send(p, "Menu.Sell_Failed");
            return 0;
        }
        plugin.lang().send(p, "Menu.Sold_Fish", "amount", count, "total", Sizes.money(total), "currency",
                s().currency);
        Fx.self(p, "ENTITY_EXPERIENCE_ORB_PICKUP", 0.7f, 1.6f);
        log(p, byEntry, count, total);
        return count;
    }

    private boolean pay(Player p, double total) {
        if (total <= 0) {
            return true;
        }
        if (!s().sellByCommand()) {
            return plugin.vault().deposit(p, total);
        }
        String cmd = s().sellCommand.replace("{player}", p.getName()).replace("<player>", p.getName())
                .replace("{amount}", Sizes.money(total)).replace("{uuid}", p.getUniqueId().toString()).trim();
        if (cmd.startsWith("/")) {
            cmd = cmd.substring(1);
        }
        try {
            // 命令模板的执行结果拿不到（大多数经济插件都返回 true），只能信它成功了
            return Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "卖鱼加钱命令出错：" + cmd, e);
            return false;
        }
    }

    private void log(Player p, Map<String, Integer> items, int count, double total) {
        if (!s().logSales) {
            return;
        }
        Date now = new Date();
        File f = new File(plugin.getDataFolder(), "logs/sales-" + new SimpleDateFormat("yyyy-MM-dd").format(now)
                + ".log");
        StringBuilder sb = new StringBuilder();
        sb.append(new SimpleDateFormat("HH:mm:ss").format(now)).append(' ').append(p.getName()).append(' ')
                .append(p.getUniqueId()).append(" 卖出 ").append(count).append(" 条 ").append(items)
                .append(" 得 ").append(Sizes.money(total)).append(' ').append(s().economy).append('\n');
        final String line = sb.toString();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> append(f, line));
    }

    private synchronized void append(File f, String line) {
        if (!f.getParentFile().exists() && !f.getParentFile().mkdirs()) {
            return;
        }
        try (Writer w = new OutputStreamWriter(new java.io.FileOutputStream(f, true), StandardCharsets.UTF_8)) {
            w.write(line);
        } catch (IOException e) {
            plugin.getLogger().log(Level.FINE, "写不了卖鱼日志", e);
        }
    }

    // ------------------------------------------------------------------ 饵

    /** 买得到的饵（Buyable，含能买的活饵）。 */
    public List<BaitEntry> buyable() {
        List<BaitEntry> list = new ArrayList<BaitEntry>();
        for (BaitEntry b : reg().baits.values()) {
            if (b.buyable && b.price > 0) {
                list.add(b);
            }
        }
        return list;
    }

    public double sellPrice(BaitEntry b) {
        return b.price * s().baitSellRatio;
    }

    public boolean buyBait(Player p, BaitEntry b, int amount) {
        if (!b.buyable || b.price <= 0 || amount <= 0) {
            return false;
        }
        if (!plugin.vault().ready()) {
            plugin.lang().send(p, "Menu.No_Economy");
            return false;
        }
        double cost = Sizes.round(b.price * amount, 2);
        if (!plugin.vault().has(p, cost)) {
            plugin.lang().send(p, "Menu.Not_Enough_Money", "price", Sizes.money(cost), "currency", s().currency);
            Fx.self(p, "ENTITY_VILLAGER_NO", 0.5f, 1f);
            return false;
        }
        if (!plugin.vault().withdraw(p, cost)) {
            plugin.lang().send(p, "Menu.Not_Enough_Money", "price", Sizes.money(cost), "currency", s().currency);
            return false;
        }
        ItemStack item = baitItem(b, amount);
        for (ItemStack left : p.getInventory().addItem(item).values()) {
            p.getWorld().dropItem(p.getLocation(), left);
        }
        plugin.lang().send(p, "Menu.Bought", "amount", amount, "bait", b.name, "price", Sizes.money(cost),
                "currency", s().currency);
        Fx.self(p, "ENTITY_EXPERIENCE_ORB_PICKUP", 0.6f, 1.4f);
        return true;
    }

    /** 饵的物品：活饵做成那条鱼（不带体长体重），普通饵用 bait.yml 的样子。 */
    public ItemStack baitItem(BaitEntry b, int amount) {
        if (b.live) {
            FishEntry f = reg().fish.get(b.id);
            if (f != null) {
                return Items.fish(f, 0, 0, amount, plugin.lang(), s().currency);
            }
        }
        return Items.bait(b, amount, plugin.lang(), s().currency, false);
    }

    /** 卖饵：all=true 卖掉背包里这种饵的全部，否则卖 1 个。 */
    public boolean sellBait(Player p, BaitEntry b, boolean all) {
        double unit = sellPrice(b);
        if (unit <= 0) {
            return false;
        }
        if (!plugin.vault().ready()) {
            plugin.lang().send(p, "Menu.No_Economy");
            return false;
        }
        int have = plugin.fishing().countBait(p, b.id);
        if (have <= 0) {
            plugin.lang().send(p, "Menu.Nothing_To_Sell_Bait");
            return false;
        }
        int n = plugin.fishing().takeBait(p, b.id, all ? have : 1);
        double total = Sizes.sellAmount(unit, n, s().rounding, s().roundingDigits);
        if (!plugin.vault().deposit(p, total)) {
            for (ItemStack left : p.getInventory().addItem(baitItem(b, n)).values()) {
                p.getWorld().dropItem(p.getLocation(), left);
            }
            plugin.lang().send(p, "Menu.Sell_Failed");
            return false;
        }
        plugin.lang().send(p, "Menu.Sold_Bait", "amount", n, "bait", b.name, "total", Sizes.money(total),
                "currency", s().currency);
        Fx.self(p, "ENTITY_EXPERIENCE_ORB_PICKUP", 0.6f, 1.4f);
        return true;
    }
}
