package com.heartlion.shadowfish.plugin.panel;

import com.google.gson.JsonObject;
import com.heartlion.shadowfish.core.model.BaitEntry;
import com.heartlion.shadowfish.core.model.FishEntry;
import com.heartlion.shadowfish.core.storage.PlayerData;
import com.heartlion.shadowfish.core.text.Template;
import com.heartlion.shadowfish.plugin.Lang;
import com.heartlion.shadowfish.plugin.ShadowFishPlugin;
import com.heartlion.shadowfish.plugin.fishing.Fx;
import com.heartlion.shadowfish.plugin.fishing.SellService;
import com.heartlion.shadowfish.plugin.menu.MenuSupport;
import com.heartlion.shadowfish.plugin.menu.Page;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * ShadowUI 和风像素菜单：左边 7 个页签（主页、我的数据、图鉴、向导、买饵、卖饵、卖鱼），右边是内容。
 * 换页签时打开另一个界面（界面名不同，旧界面的关闭事件不会误关新的）；同一页里翻页、选中、买卖后的刷新
 * 一律用 updateComponent（经 PanelState 合并成完整组件再发）。
 * 客户端没装 ShadowUI、配置关掉、或者面板出错时，退回箱子界面。
 */
public final class FishPanels {
    public static final String PREFIX = "shadowfish_";
    static final int W = 300;
    static final int H = 190;
    static final int GX = 78;
    static final int GY = 24;
    static final int CELL = 22;
    static final int COLS = 9;
    static final int ROWS = 4;
    static final int PER = COLS * ROWS;
    static final int DX = 78;
    static final int DY = 118;
    static final int LINES = 4;

    /** 一个打开着的面板。 */
    final class View {
        final Player viewer;
        final Page page;
        int pageNo;
        int selected = -1;
        PanelState state;
        List<Object> items = Collections.emptyList();

        View(Player viewer, Page page, int pageNo) {
            this.viewer = viewer;
            this.page = page;
            this.pageNo = pageNo;
        }

        String gui() {
            return PREFIX + page.key.toLowerCase(Locale.ROOT);
        }
    }

    private final ShadowFishPlugin plugin;
    private final ShadowUi ui;
    private final MenuSupport data;
    private final Map<UUID, View> sessions = new ConcurrentHashMap<UUID, View>();
    private volatile PanelTheme theme;

    /** ui 为 null 表示服务器上没有 ShadowUI。 */
    public FishPanels(ShadowFishPlugin plugin, ShadowUi ui, MenuSupport data) {
        this.plugin = plugin;
        this.ui = ui;
        this.data = data;
        export("wafu");
        export("plain");
        reload();
    }

    public void reload() {
        theme = loadTheme(plugin.registry().settings.panelTheme);
    }

    public PanelTheme theme() {
        return theme;
    }

    private void export(String name) {
        File f = new File(plugin.getDataFolder(), "panels/" + name + ".json");
        if (f.exists()) {
            return;
        }
        String text = bundled(name);
        if (text == null) {
            return;
        }
        try {
            Files.createDirectories(f.getParentFile().toPath());
            Files.write(f.toPath(), text.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "写不出面板主题 " + f, e);
        }
    }

    private static String bundled(String name) {
        InputStream in = FishPanels.class.getResourceAsStream("/panels/" + name + ".json");
        if (in == null) {
            return null;
        }
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        } finally {
            try {
                in.close();
            } catch (IOException ignored) {
                // 读完了
            }
        }
    }

    private PanelTheme loadTheme(String name) {
        String safe = name == null ? "wafu" : name.replaceAll("[^A-Za-z0-9_\\-]", "");
        File f = new File(plugin.getDataFolder(), "panels/" + safe + ".json");
        try {
            if (f.isFile()) {
                return PanelTheme.parse(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
            }
            plugin.getLogger().warning("找不到面板主题 " + f + "，用内置的和风像素主题");
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "面板主题 " + f + " 读不了，用内置的和风像素主题", e);
        }
        return PanelTheme.parse(bundled("wafu"));
    }

    // ------------------------------------------------------------------ 能不能用

    public boolean enabled() {
        return ui != null && plugin.registry().settings.shadowUiMenu;
    }

    public boolean canShow(Player p) {
        if (!enabled()) {
            return false;
        }
        try {
            return ui.canShowPanel(p);
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    public boolean owns(String gui) {
        return gui != null && gui.startsWith(PREFIX);
    }

    private Lang lang() {
        return plugin.lang();
    }

    // ------------------------------------------------------------------ 打开 / 事件

    /** 打开某一页。返回 false 表示这个玩家不能用面板（调用方改开箱子界面）。 */
    public boolean open(Player p, Page page, int pageNo) {
        if (!canShow(p)) {
            return false;
        }
        String problem = data.problem(p, page);
        if (problem != null) {
            lang().send(p, problem);
            return true;
        }
        View v = new View(p, page, pageNo);
        try {
            v.items = items(v);
            JsonObject json = build(v);
            v.state = PanelState.of(json);
            sessions.put(p.getUniqueId(), v);
            p.closeInventory();
            ui.open(p, json);
            return true;
        } catch (RuntimeException | LinkageError e) {
            sessions.remove(p.getUniqueId(), v);
            plugin.getLogger().log(Level.WARNING, "ShadowUI 面板打不开，改用箱子界面", e);
            return false;
        }
    }

    public void click(Player p, String gui, String action) {
        View v = sessions.get(p.getUniqueId());
        if (v == null || !v.gui().equals(gui) || action == null) {
            return;
        }
        try {
            handle(v, action);
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "处理面板点击出错：" + action, e);
        }
    }

    public void closed(Player p, String gui) {
        View v = sessions.get(p.getUniqueId());
        if (v != null && v.gui().equals(gui)) {
            sessions.remove(p.getUniqueId(), v);
        }
    }

    public void quit(Player p) {
        sessions.remove(p.getUniqueId());
    }

    public void closeAll() {
        for (View v : new ArrayList<View>(sessions.values())) {
            try {
                ui.close(v.viewer, v.gui());
            } catch (RuntimeException | LinkageError ignored) {
                // 关服时不管
            }
        }
        sessions.clear();
    }

    private void sound(Player p) {
        Fx.self(p, "UI_BUTTON_CLICK", 0.4f, 1.2f);
    }

    private void handle(View v, String action) {
        Player p = v.viewer;
        if (action.equals("close")) {
            ui.close(p, v.gui());
            sessions.remove(p.getUniqueId(), v);
            return;
        }
        if (action.startsWith("tab:")) {
            sound(p);
            open(p, Page.valueOf(action.substring(4)), 0);
            return;
        }
        if (action.equals("prev") || action.equals("next")) {
            int pages = pages(v);
            int np = v.pageNo + (action.equals("next") ? 1 : -1);
            if (np >= 0 && np < pages) {
                sound(p);
                v.pageNo = np;
                v.selected = -1;
                refresh(v);
            }
            return;
        }
        if (action.startsWith("cell:")) {
            int i = Integer.parseInt(action.substring(5));
            int index = v.pageNo * PER + i;
            if (index < v.items.size()) {
                sound(p);
                v.selected = index;
                refresh(v);
            }
            return;
        }
        if (action.startsWith("act:")) {
            act(v, action.substring(4));
        }
    }

    private void act(View v, String what) {
        Player p = v.viewer;
        Object sel = v.selected >= 0 && v.selected < v.items.size() ? v.items.get(v.selected) : null;
        switch (v.page) {
            case BUY_BAIT:
                if (sel instanceof BaitEntry) {
                    int n = what.equals("buy64") ? 64 : what.equals("buy16") ? 16 : 1;
                    plugin.sell().buyBait(p, (BaitEntry) sel, n);
                }
                break;
            case SELL_BAIT:
                if (sel instanceof BaitEntry) {
                    plugin.sell().sellBait(p, (BaitEntry) sel, what.equals("sellall"));
                }
                break;
            case SELL_FISH:
                if (what.equals("sellall")) {
                    plugin.sell().sellFish(p, null);
                } else if (sel instanceof SellService.Stack) {
                    plugin.sell().sellFish(p, ((SellService.Stack) sel).entry.id);
                }
                break;
            default:
                return;
        }
        Object keep = sel;
        v.items = items(v);
        v.selected = keep == null ? -1 : indexOf(v.items, keep);
        if (v.pageNo >= pages(v)) {
            v.pageNo = Math.max(0, pages(v) - 1);
        }
        refresh(v);
    }

    private static int indexOf(List<Object> items, Object keep) {
        for (int i = 0; i < items.size(); i++) {
            Object o = items.get(i);
            if (o == keep) {
                return i;
            }
            if (o instanceof SellService.Stack && keep instanceof SellService.Stack
                    && ((SellService.Stack) o).entry == ((SellService.Stack) keep).entry) {
                return i;
            }
        }
        return -1;
    }

    private int pages(View v) {
        return Math.max(1, (v.items.size() + PER - 1) / PER);
    }

    // ------------------------------------------------------------------ 数据

    private List<Object> items(View v) {
        List<Object> list = new ArrayList<Object>();
        switch (v.page) {
            case CAREER:
                list.addAll(data.dex());
                break;
            case BUY_BAIT:
                list.addAll(plugin.sell().buyable());
                break;
            case SELL_BAIT:
                list.addAll(data.baitsInInventory(v.viewer).keySet());
                break;
            case SELL_FISH:
                list.addAll(plugin.sell().fishInInventory(v.viewer).values());
                break;
            default:
                break;
        }
        return list;
    }

    private boolean grid(Page page) {
        return page == Page.CAREER || page == Page.BUY_BAIT || page == Page.SELL_BAIT || page == Page.SELL_FISH;
    }

    private ItemStack icon(View v, Object o) {
        if (o instanceof FishEntry) {
            return data.dexIcon((FishEntry) o);
        }
        if (o instanceof BaitEntry) {
            return plugin.sell().baitItem((BaitEntry) o, 1);
        }
        if (o instanceof SellService.Stack) {
            SellService.Stack st = (SellService.Stack) o;
            ItemStack it = data.dexIcon(st.entry);
            it.setAmount(Math.min(64, Math.max(1, st.amount)));
            return it;
        }
        return null;
    }

    /** 选中项的说明（最多 LINES 行），和右边按钮能不能按。 */
    private List<String> detail(View v) {
        Object sel = v.selected >= 0 && v.selected < v.items.size() ? v.items.get(v.selected) : null;
        PlayerData d = plugin.players().get(v.viewer);
        String cur = plugin.registry().settings.currency;
        List<String> out = new ArrayList<String>();
        if (sel instanceof FishEntry) {
            FishEntry f = (FishEntry) sel;
            out.add(data.caught(f, d) ? Template.color(f.name) : lang().get("Menu.Locked"));
            out.addAll(data.dexLore(f, d));
        } else if (sel instanceof BaitEntry && v.page == Page.BUY_BAIT) {
            BaitEntry b = (BaitEntry) sel;
            out.add(Template.color(b.name));
            out.add(lang().get("Item.Bait_Price", "price", data.money(b.price), "currency", cur));
            if (b.requirement.level > 1) {
                out.add(lang().get("Item.Bait_Level", "level", b.requirement.level));
            }
            double bal = plugin.vault().ready() ? plugin.vault().balance(v.viewer) : -1;
            if (bal >= 0) {
                out.add("§7余额：§f" + data.money(Math.floor(bal * 100) / 100) + " " + cur);
            }
        } else if (sel instanceof BaitEntry) {
            BaitEntry b = (BaitEntry) sel;
            out.add(Template.color(b.name));
            out.addAll(lang().list("Menu.Sell_Bait_Lore", "price", data.money(plugin.sell().sellPrice(b)), "currency",
                    cur, "amount", plugin.fishing().countBait(v.viewer, b.id)));
        } else if (sel instanceof SellService.Stack) {
            SellService.Stack st = (SellService.Stack) sel;
            out.add(Template.color(st.entry.name));
            out.addAll(lang().list("Menu.Sell_Fish_Lore", "amount", st.amount, "total",
                    data.money(plugin.sell().amount(st.entry.price, st.amount)), "currency", cur));
        } else if (v.page == Page.SELL_FISH) {
            double all = 0;
            for (Object o : v.items) {
                SellService.Stack st = (SellService.Stack) o;
                all += st.entry.price * st.amount;
            }
            out.add(v.items.isEmpty() ? lang().get("Menu.Nothing_To_Sell").replaceAll("^.*?§7", "§7")
                    : lang().get("Menu.Sell_All", "total", data.money(plugin.sell().amount(all, 1)), "currency", cur));
        }
        while (out.size() > LINES) {
            out.remove(out.size() - 1);
        }
        return out;
    }

    // ------------------------------------------------------------------ JSON

    JsonObject build(View v) {
        PanelTheme t = theme;
        JsonObject root = t.root(v.gui(), "panel", W, H);
        PanelTheme.add(root, t.title("title", 10, 5, 200, Template.strip(lang().get(v.page.titleKey()))));
        PanelTheme.add(root, t.button("close", W - 18, 3, 14, 14, "×", "close"));
        int y = 24;
        for (Page pg : data.visible(v.viewer)) {
            PanelTheme.add(root, t.tab("tab_" + pg.name().toLowerCase(Locale.ROOT), 6, y, 60, 20,
                    Template.strip(lang().get(pg.tabKey())), "tab:" + pg.name(), pg == v.page));
            y += 22;
        }
        if (grid(v.page)) {
            buildGrid(root, v);
        } else {
            buildText(root, v);
        }
        return root;
    }

    private void buildText(JsonObject root, View v) {
        PanelTheme t = theme;
        PlayerData d = plugin.players().get(v.viewer);
        List<String> lines;
        if (v.page == Page.GUIDE) {
            lines = lang().list("Guide.Lines");
            for (int i = 0; i < lines.size() && i < 7; i++) {
                JsonObject o = t.text("g" + i, 80, 26 + i * 22, 210, lines.get(i), "text", "left");
                o.addProperty("height", 20);
                o.addProperty("wrap", true);
                PanelTheme.add(root, o);
            }
            return;
        }
        lines = lang().list("Player.Lines", data.playerVars(v.viewer, d));
        int max = v.page == Page.MAIN ? 5 : lines.size();
        int top = v.page == Page.MAIN ? 50 : 30;
        for (int i = 0; i < lines.size() && i < max && i < 11; i++) {
            PanelTheme.add(root, t.text("l" + i, 84, top + i * 13, 200, lines.get(i), "text", "left"));
        }
        if (v.page == Page.MAIN) {
            PanelTheme.add(root, t.text("hello", 84, 28, 200, "§l" + v.viewer.getName(), "price", "left"));
            int by = top + max * 13 + 6;
            PanelTheme.add(root, t.image("exp_bg", 84, by, 200, 8, "bar_bg"));
            int fw = (int) Math.round(data.expRatio(d) * 198);
            if (fw > 0) {
                PanelTheme.add(root, t.image("exp", 85, by + 1, fw, 6, "bar_fill"));
            }
            PanelTheme.add(root, PanelTheme.slot("rod", 262, 26, ItemJson.item("minecraft:fishing_rod", 1, 0, null),
                    1.5));
            List<String> guide = lang().list("Guide.Lines");
            if (guide.size() > 2) {
                JsonObject o = t.text("tip", 84, by + 16, 206, guide.get(2), "muted", "left");
                o.addProperty("height", 20);
                o.addProperty("wrap", true);
                PanelTheme.add(root, o);
            }
        }
    }

    private void buildGrid(JsonObject root, View v) {
        PanelTheme t = theme;
        for (int i = 0; i < PER; i++) {
            int x = GX + (i % COLS) * CELL;
            int y = GY + (i / COLS) * CELL;
            PanelTheme.add(root, t.cell("cell_" + i, x, y, CELL, CELL, "cell:" + i, "cell", "cell_hover"));
            JsonObject slot = PanelTheme.slot("slot_" + i, x + 3, y + 3, ItemJson.item("minecraft:air", 1, 0, null), 1.0);
            PanelTheme.add(root, slot);
            JsonObject lock = t.image("lock_" + i, x + 3, y + 3, 16, 16, "cell_locked");
            lock.addProperty("zIndex", 2);
            PanelTheme.add(root, lock);
        }
        JsonObject sel = t.image("sel", GX, GY, CELL, CELL, "cell_sel");
        sel.addProperty("zIndex", 3);
        PanelTheme.add(root, sel);
        for (int i = 0; i < LINES; i++) {
            PanelTheme.add(root, t.text("d" + i, DX, DY + i * 11, 144, "", i == 0 ? "price" : "text", "left"));
        }
        PanelTheme.add(root, t.button("prev", DX, 168, 22, 14, "<", "prev"));
        PanelTheme.add(root, t.button("next", DX + 26, 168, 22, 14, ">", "next"));
        PanelTheme.add(root, t.text("pageno", DX + 54, 171, 80, "", "muted", "left"));
        String[][] acts = actions(v.page);
        for (int i = 0; i < acts.length; i++) {
            PanelTheme.add(root, t.button("act_" + i, 228, 120 + i * 20, 60, 16, acts[i][1], "act:" + acts[i][0]));
        }
        fill(root, v);
    }

    private static String[][] actions(Page page) {
        switch (page) {
            case BUY_BAIT:
                return new String[][]{{"buy1", "买 1 个"}, {"buy16", "买 16 个"}, {"buy64", "买 64 个"}};
            case SELL_BAIT:
                return new String[][]{{"sell1", "卖 1 个"}, {"sellall", "全部卖出"}};
            case SELL_FISH:
                return new String[][]{{"sellthis", "卖这种"}, {"sellall", "全部卖出"}};
            default:
                return new String[0][];
        }
    }

    /** 把格子、说明、页码填进打开时的 JSON（直接改组件，不发包）。 */
    private void fill(JsonObject root, View v) {
        for (JsonObject patch : patches(v)) {
            String id = patch.get("id").getAsString();
            for (com.google.gson.JsonElement e : root.getAsJsonArray("components")) {
                JsonObject c = e.getAsJsonObject();
                if (c.get("id").getAsString().equals(id)) {
                    for (Map.Entry<String, com.google.gson.JsonElement> kv : patch.entrySet()) {
                        c.add(kv.getKey(), kv.getValue());
                    }
                }
            }
        }
    }

    private void refresh(View v) {
        for (JsonObject patch : patches(v)) {
            JsonObject full = v.state.apply(patch);
            if (full == null) {
                continue;
            }
            try {
                ui.update(v.viewer, v.gui(), full);
            } catch (RuntimeException | LinkageError e) {
                plugin.getLogger().log(Level.FINE, "面板更新失败", e);
                return;
            }
        }
    }

    /** 当前页所有会变的组件。 */
    private List<JsonObject> patches(View v) {
        List<JsonObject> out = new ArrayList<JsonObject>();
        PlayerData d = plugin.players().get(v.viewer);
        int pages = pages(v);
        for (int i = 0; i < PER; i++) {
            int index = v.pageNo * PER + i;
            Object o = index < v.items.size() ? v.items.get(index) : null;
            boolean locked = o instanceof FishEntry && !data.caught((FishEntry) o, d);
            ItemStack icon = o == null || locked ? null : icon(v, o);
            out.add(PanelTheme.patch("cell_" + i, "enabled", o != null));
            out.add(PanelTheme.patch("slot_" + i, "visible", icon != null, "item",
                    icon == null ? ItemJson.item("minecraft:air", 1, 0, null) : ItemJson.of(icon, plugin.getLogger())));
            out.add(PanelTheme.patch("lock_" + i, "visible", locked));
        }
        int rel = v.selected - v.pageNo * PER;
        boolean selVisible = rel >= 0 && rel < PER;
        out.add(PanelTheme.patch("sel", "visible", selVisible, "x", GX + (selVisible ? rel % COLS : 0) * CELL,
                "y", GY + (selVisible ? rel / COLS : 0) * CELL));
        List<String> lines = detail(v);
        for (int i = 0; i < LINES; i++) {
            out.add(PanelTheme.patch("d" + i, "text", i < lines.size() ? lines.get(i) : ""));
        }
        out.add(PanelTheme.patch("prev", "enabled", v.pageNo > 0));
        out.add(PanelTheme.patch("next", "enabled", v.pageNo + 1 < pages));
        out.add(PanelTheme.patch("pageno", "text", Template.strip(lang().get("Menu.Page", "page", v.pageNo + 1,
                "pages", pages))));
        boolean hasSel = v.selected >= 0;
        String[][] acts = actions(v.page);
        for (int i = 0; i < acts.length; i++) {
            boolean on = hasSel || acts[i][0].equals("sellall") && v.page == Page.SELL_FISH && !v.items.isEmpty();
            out.add(PanelTheme.patch("act_" + i, "enabled", on));
        }
        return out;
    }
}
