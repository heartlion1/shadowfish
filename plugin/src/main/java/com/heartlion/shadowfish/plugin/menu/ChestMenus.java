package com.heartlion.shadowfish.plugin.menu;

import com.heartlion.shadowfish.core.model.BaitEntry;
import com.heartlion.shadowfish.core.model.FishEntry;
import com.heartlion.shadowfish.core.storage.PlayerData;
import com.heartlion.shadowfish.plugin.Lang;
import com.heartlion.shadowfish.plugin.ShadowFishPlugin;
import com.heartlion.shadowfish.plugin.fishing.Fx;
import com.heartlion.shadowfish.plugin.fishing.SellService;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** 箱子界面版的钓鱼菜单（客户端没装 ShadowUI、或者关了面板时用）。 */
public final class ChestMenus {
    private static final int PER_PAGE = 45;
    private final ShadowFishPlugin plugin;
    private final MenuSupport data;

    public ChestMenus(ShadowFishPlugin plugin, MenuSupport data) {
        this.plugin = plugin;
        this.data = data;
    }

    private Lang lang() {
        return plugin.lang();
    }

    private static ItemStack icon(Material m, String name, List<String> lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.setDisplayName(name);
        if (lore != null && !lore.isEmpty()) {
            meta.setLore(lore);
        }
        meta.addItemFlags(ItemFlag.values());
        it.setItemMeta(meta);
        return it;
    }

    private static ItemStack withLore(ItemStack base, List<String> extra) {
        ItemStack it = base.clone();
        ItemMeta meta = it.getItemMeta();
        List<String> lore = meta.hasLore() ? new ArrayList<String>(meta.getLore()) : new ArrayList<String>();
        lore.addAll(extra);
        meta.setLore(lore);
        it.setItemMeta(meta);
        return it;
    }

    public void open(Player p, Page page, int pageNo) {
        String problem = data.problem(p, page);
        if (problem != null) {
            lang().send(p, problem);
            return;
        }
        switch (page) {
            case PLAYER:
                player(p);
                break;
            case CAREER:
                career(p, pageNo);
                break;
            case GUIDE:
                guide(p);
                break;
            case BUY_BAIT:
                buy(p, pageNo);
                break;
            case SELL_BAIT:
                sellBait(p);
                break;
            case SELL_FISH:
                sellFish(p);
                break;
            default:
                main(p);
                break;
        }
    }

    private void click(Player p) {
        Fx.self(p, "UI_BUTTON_CLICK", 0.4f, 1.2f);
    }

    private void nav(ChestMenu m, Player p, int rows, Page page, int pageNo, int pages) {
        int base = (rows - 1) * 9;
        m.set(base, icon(Material.ARROW, lang().get("Menu.Back"), null), c -> {
            click(p);
            open(p, Page.MAIN, 0);
        });
        if (pages > 1) {
            if (pageNo > 0) {
                m.set(base + 3, icon(Material.PAPER, lang().get("Menu.Prev"), null), c -> open(p, page, pageNo - 1));
            }
            m.set(base + 4, icon(Material.MAP, lang().get("Menu.Page", "page", pageNo + 1, "pages", pages), null),
                    null);
            if (pageNo + 1 < pages) {
                m.set(base + 5, icon(Material.PAPER, lang().get("Menu.Next"), null), c -> open(p, page, pageNo + 1));
            }
        }
        m.set(base + 8, icon(Material.BARRIER, lang().get("Menu.Close"), null), c -> p.closeInventory());
    }

    private void main(Player p) {
        ChestMenu m = new ChestMenu(3, lang().get("Menu.Title_Main"));
        PlayerData d = plugin.players().get(p);
        Object[] vars = data.playerVars(p, d);
        Object[][] entries = {
            {Page.PLAYER, Material.BOOK, 10},
            {Page.CAREER, Material.BOOKSHELF, 11},
            {Page.GUIDE, Material.MAP, 12},
            {Page.BUY_BAIT, Material.SEEDS, 14},
            {Page.SELL_BAIT, Material.BREAD, 15},
            {Page.SELL_FISH, Material.RAW_FISH, 16},
        };
        for (Object[] e : entries) {
            final Page pg = (Page) e[0];
            if (data.problem(p, pg) != null) {
                continue;
            }
            List<String> lore = pg == Page.PLAYER ? lang().list("Player.Lines", vars) : null;
            m.set((Integer) e[2], icon((Material) e[1], lang().get(pg.tabKey()), lore), c -> {
                click(p);
                open(p, pg, 0);
            });
        }
        m.set(22, icon(Material.FISHING_ROD, lang().get("Menu.Title_Main"), lang().list("Player.Lines", vars)), null);
        m.set(26, icon(Material.BARRIER, lang().get("Menu.Close"), null), c -> p.closeInventory());
        p.openInventory(m.getInventory());
    }

    private void player(Player p) {
        ChestMenu m = new ChestMenu(3, lang().get("Menu.Title_Player"));
        PlayerData d = plugin.players().get(p);
        m.set(13, icon(Material.BOOK, "§b" + p.getName(), lang().list("Player.Lines", data.playerVars(p, d))), null);
        nav(m, p, 3, Page.PLAYER, 0, 1);
        p.openInventory(m.getInventory());
    }

    private void guide(Player p) {
        ChestMenu m = new ChestMenu(3, lang().get("Menu.Title_Guide"));
        m.set(13, icon(Material.MAP, lang().get("Menu.Main_Guide"), lang().list("Guide.Lines")), null);
        nav(m, p, 3, Page.GUIDE, 0, 1);
        p.openInventory(m.getInventory());
    }

    private void career(Player p, int pageNo) {
        List<FishEntry> all = data.dex();
        int pages = Math.max(1, (all.size() + PER_PAGE - 1) / PER_PAGE);
        int pg = Math.max(0, Math.min(pageNo, pages - 1));
        ChestMenu m = new ChestMenu(6, lang().get("Menu.Title_Career"));
        PlayerData d = plugin.players().get(p);
        for (int i = 0; i < PER_PAGE && pg * PER_PAGE + i < all.size(); i++) {
            FishEntry f = all.get(pg * PER_PAGE + i);
            if (data.caught(f, d)) {
                m.set(i, withLore(data.dexIcon(f), data.dexLore(f, d)), null);
            } else {
                m.set(i, icon(Material.STAINED_GLASS_PANE, lang().get("Menu.Locked"), data.dexLore(f, d)), null);
            }
        }
        nav(m, p, 6, Page.CAREER, pg, pages);
        p.openInventory(m.getInventory());
    }

    private void buy(Player p, int pageNo) {
        List<BaitEntry> list = plugin.sell().buyable();
        int pages = Math.max(1, (list.size() + PER_PAGE - 1) / PER_PAGE);
        int pg = Math.max(0, Math.min(pageNo, pages - 1));
        ChestMenu m = new ChestMenu(6, lang().get("Menu.Title_Buy_Bait"));
        String cur = plugin.registry().settings.currency;
        for (int i = 0; i < PER_PAGE && pg * PER_PAGE + i < list.size(); i++) {
            final BaitEntry b = list.get(pg * PER_PAGE + i);
            ItemStack it = withLore(plugin.sell().baitItem(b, 1), lang().list("Menu.Buy_Lore", "price",
                    data.money(b.price), "currency", cur));
            m.set(i, it, c -> {
                int n = c == ClickType.RIGHT ? 16 : c == ClickType.SHIFT_LEFT ? 64 : c == ClickType.LEFT ? 1 : 0;
                if (n > 0) {
                    plugin.sell().buyBait(p, b, n);
                }
            });
        }
        nav(m, p, 6, Page.BUY_BAIT, pg, pages);
        p.openInventory(m.getInventory());
    }

    private void sellBait(Player p) {
        ChestMenu m = new ChestMenu(6, lang().get("Menu.Title_Sell_Bait"));
        String cur = plugin.registry().settings.currency;
        int i = 0;
        for (Map.Entry<BaitEntry, Integer> e : data.baitsInInventory(p).entrySet()) {
            if (i >= PER_PAGE) {
                break;
            }
            final BaitEntry b = e.getKey();
            ItemStack it = withLore(plugin.sell().baitItem(b, 1), lang().list("Menu.Sell_Bait_Lore", "price",
                    data.money(plugin.sell().sellPrice(b)), "currency", cur, "amount", e.getValue()));
            m.set(i++, it, c -> {
                if (c == ClickType.LEFT || c == ClickType.RIGHT) {
                    plugin.sell().sellBait(p, b, c == ClickType.RIGHT);
                    Bukkit.getScheduler().runTask(plugin, () -> sellBait(p));
                }
            });
        }
        nav(m, p, 6, Page.SELL_BAIT, 0, 1);
        p.openInventory(m.getInventory());
    }

    private void sellFish(Player p) {
        ChestMenu m = new ChestMenu(6, lang().get("Menu.Title_Sell_Fish"));
        String cur = plugin.registry().settings.currency;
        Map<String, SellService.Stack> stacks = plugin.sell().fishInInventory(p);
        int i = 0;
        double all = 0;
        for (SellService.Stack st : stacks.values()) {
            all += st.entry.price * st.amount;
            if (i >= PER_PAGE) {
                continue;
            }
            final String id = st.entry.id;
            ItemStack it = withLore(data.dexIcon(st.entry), lang().list("Menu.Sell_Fish_Lore", "amount", st.amount,
                    "total", data.money(plugin.sell().amount(st.entry.price, st.amount)), "currency", cur));
            m.set(i++, it, c -> {
                plugin.sell().sellFish(p, id);
                Bukkit.getScheduler().runTask(plugin, () -> sellFish(p));
            });
        }
        if (!stacks.isEmpty()) {
            m.set(49, icon(Material.EMERALD, lang().get("Menu.Sell_All", "total", data.money(plugin.sell().amount(all,
                    1)), "currency", cur), Arrays.<String>asList()), c -> {
                plugin.sell().sellFish(p, null);
                Bukkit.getScheduler().runTask(plugin, () -> sellFish(p));
            });
        }
        nav(m, p, 6, Page.SELL_FISH, 0, 1);
        p.openInventory(m.getInventory());
    }
}
