package com.heartlion.shadowfish.plugin;

import com.google.gson.JsonObject;
import com.heartlion.shadowfish.core.config.Node;
import com.heartlion.shadowfish.core.model.BaitEntry;
import com.heartlion.shadowfish.core.model.FishEntry;
import com.heartlion.shadowfish.core.storage.PlayerData;
import com.heartlion.shadowfish.core.logic.Sizes;
import com.heartlion.shadowfish.plugin.command.BaitCommand;
import com.heartlion.shadowfish.plugin.command.FishCommand;
import com.heartlion.shadowfish.plugin.data.Players;
import com.heartlion.shadowfish.plugin.fight.FightManager;
import com.heartlion.shadowfish.plugin.fight.FightView;
import com.heartlion.shadowfish.plugin.fight.HudView;
import com.heartlion.shadowfish.plugin.fight.ShadowHud;
import com.heartlion.shadowfish.plugin.fight.TextView;
import com.heartlion.shadowfish.plugin.fishing.FishingListener;
import com.heartlion.shadowfish.plugin.fishing.FishingService;
import com.heartlion.shadowfish.plugin.fishing.Fx;
import com.heartlion.shadowfish.plugin.fishing.SellService;
import com.heartlion.shadowfish.plugin.hook.PapiExpansion;
import com.heartlion.shadowfish.plugin.hook.SkillApiBridge;
import com.heartlion.shadowfish.plugin.hook.VaultBridge;
import com.heartlion.shadowfish.plugin.menu.ChestMenuListener;
import com.heartlion.shadowfish.plugin.menu.ChestMenus;
import com.heartlion.shadowfish.plugin.menu.MenuSupport;
import com.heartlion.shadowfish.plugin.menu.Page;
import com.heartlion.shadowfish.plugin.panel.FishPanels;
import com.heartlion.shadowfish.plugin.panel.PanelTheme;
import com.heartlion.shadowfish.plugin.panel.ShadowUi;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

/** ShadowFish 主类：读配置、接上 ShadowUI / Vault / PAPI / SkillAPI、注册事件和指令。 */
public final class ShadowFishPlugin extends JavaPlugin {
    private static final String[] DEFAULTS = {
        "Configuration/config.yml", "Configuration/fish.yml", "Configuration/bait.yml",
        "Configuration/placeholder.yml", "Language/lang_zh.yml", "resourcepack/ShadowFish-wafu-1.12.2.zip"};

    private DataFiles files;
    private volatile Registry registry;
    private volatile Lang lang;
    private Players players;
    private FightManager fights;
    private FishingService fishing;
    private SellService sell;
    private VaultBridge vault;
    private SkillApiBridge skillApi;
    private boolean papi;
    private ShadowUi ui;
    private ShadowHud hud;
    private MenuSupport menuSupport;
    private ChestMenus chestMenus;
    private FishPanels panels;
    private final Map<UUID, BukkitTask> biteTasks = new ConcurrentHashMap<UUID, BukkitTask>();

    @Override
    public void onEnable() {
        files = new DataFiles(getDataFolder(), getLogger());
        if (files.importDreamFish(getDataFolder().getParentFile())) {
            getLogger().info("第一次启动：已从 plugins/DreamFish 复制配置和语言文件（原文件没动）。");
        }
        for (String d : DEFAULTS) {
            files.saveDefault(d);
        }
        Registry reg = Registry.load(files, getLogger());
        if (reg == null) {
            getLogger().severe("config.yml 读不了，插件不启用。修好后重启服务器。");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        registry = reg;
        lang = loadLang(reg);

        players = new Players(this);
        if (!players.open(reg.settings, getDataFolder())) {
            getLogger().severe("数据库连不上，插件不启用（不会用空数据覆盖玩家进度）。");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        vault = new VaultBridge(getLogger());
        skillApi = new SkillApiBridge(getLogger());
        fishing = new FishingService(this);
        sell = new SellService(this);
        menuSupport = new MenuSupport(this);
        chestMenus = new ChestMenus(this, menuSupport);

        hookShadowUi();
        panels = new FishPanels(this, ui, menuSupport);
        if (ui != null) {
            registerShadowUiListener();
        }

        fights = new FightManager(this, reg.settings, this::viewFor, fishing::onFightEnd);
        fights.startTask();

        getServer().getPluginManager().registerEvents(new FishingListener(this), this);
        getServer().getPluginManager().registerEvents(new ChestMenuListener(getLogger()), this);

        FishCommand fc = new FishCommand(this);
        getCommand("shadowfish").setExecutor(fc);
        getCommand("shadowfish").setTabCompleter(fc);
        BaitCommand bc = new BaitCommand(this);
        getCommand("bait").setExecutor(bc);
        getCommand("bait").setTabCompleter(bc);

        Plugin p = getServer().getPluginManager().getPlugin("PlaceholderAPI");
        if (p != null && p.isEnabled()) {
            try {
                PapiExpansion.registerAll(getDescription().getVersion(), this::placeholder);
                papi = true;
                getLogger().info("已注册 PlaceholderAPI 变量 %dreamfish_*% 和 %shadowfish_*%");
            } catch (LinkageError | RuntimeException e) {
                getLogger().log(Level.WARNING, "PlaceholderAPI 注册失败", e);
            }
        }
        for (Player online : Bukkit.getOnlinePlayers()) {
            players.join(online);
        }
        // 经济插件可能比本插件晚启用，等服务器加载完再看 Vault
        Bukkit.getScheduler().runTask(this, () -> {
            if (!vault.ready()) {
                getLogger().warning("没找到可用的 Vault 经济："
                        + (registry.settings.sellByCommand() ? "" : "卖鱼、") + "买饵、卖饵会提示玩家没有经济插件。"
                        + "装上 Vault 和一个经济插件后重启即可。");
            }
        });
        getLogger().info("ShadowFish 已启用：" + reg.fish.size() + " 种鱼/杂物，" + reg.baits.size() + " 种饵"
                + (ui != null ? "，已接上 ShadowUI" : "，没找到 ShadowUI（用箱子菜单和文字搏鱼条）"));
    }

    @Override
    public void onDisable() {
        if (fights != null) {
            fights.stopAll();
        }
        for (BukkitTask t : biteTasks.values()) {
            t.cancel();
        }
        biteTasks.clear();
        if (panels != null && ui != null) {
            panels.closeAll();
        }
        if (players != null) {
            players.close();
        }
        for (World w : Bukkit.getWorlds()) {
            for (Entity e : w.getEntities()) {
                if (e.getScoreboardTags().contains(FightManager.VISUAL_TAG)) {
                    e.remove();
                }
            }
        }
    }

    private Lang loadLang(Registry reg) {
        String loc = reg.settings.locale == null ? "zh" : reg.settings.locale.trim();
        String path = "Language/lang_" + loc + ".yml";
        Node user = files.load(path);
        if (user == null && !loc.equals("zh")) {
            getLogger().warning("找不到 " + path + "，用 lang_zh.yml");
            user = files.load("Language/lang_zh.yml");
        }
        return new Lang(user, DataFiles.bundled("Language/lang_zh.yml"), files.load("Configuration/placeholder.yml"));
    }

    private void hookShadowUi() {
        Plugin p = getServer().getPluginManager().getPlugin("ShadowUIPlugin");
        if (p == null || !p.isEnabled()) {
            return;
        }
        try {
            Object api = Class.forName("com.heartlion.shadowfish.plugin.panel.shadowui.ShadowUiApi")
                    .getConstructor().newInstance();
            ui = (ShadowUi) api;
            hud = (ShadowHud) api;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            getLogger().log(Level.WARNING, "ShadowUI 版本不对，接不上（改用箱子菜单和文字搏鱼条）", e);
            ui = null;
            hud = null;
        }
    }

    private void registerShadowUiListener() {
        try {
            Listener l = (Listener) Class.forName("com.heartlion.shadowfish.plugin.panel.shadowui.ShadowUiListener")
                    .getConstructor(FishPanels.class).newInstance(panels);
            getServer().getPluginManager().registerEvents(l, this);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            getLogger().log(Level.WARNING, "ShadowUI 界面事件注册失败，面板按钮会没反应，改用箱子菜单", e);
            ui = null;
            hud = null;
            panels = new FishPanels(this, null, menuSupport);
        }
    }

    private FightView viewFor(Player p) {
        Registry reg = registry;
        TextView text = new TextView(reg.settings, lang);
        if (hud == null || !reg.settings.shadowUiHud) {
            return text;
        }
        try {
            if (!hud.supports(p)) {
                return text;
            }
        } catch (RuntimeException | LinkageError e) {
            return text;
        }
        PanelTheme t = panels.theme();
        return new HudView(hud, lang, t.textures(), t.texture(""), t.color("hudText"), text);
    }

    // ------------------------------------------------------------------ 对外

    public Registry registry() {
        return registry;
    }

    public Lang lang() {
        return lang;
    }

    public Players players() {
        return players;
    }

    public FightManager fights() {
        return fights;
    }

    public FishingService fishing() {
        return fishing;
    }

    public SellService sell() {
        return sell;
    }

    public VaultBridge vault() {
        return vault;
    }

    public SkillApiBridge skillApi() {
        return skillApi;
    }

    public boolean papi() {
        return papi;
    }

    public FishPanels panels() {
        return panels;
    }

    /** 打开菜单：能用 ShadowUI 面板就用，不能就开箱子界面。 */
    public void openMenu(Player p, Page page, int pageNo) {
        if (panels != null && panels.open(p, page, pageNo)) {
            return;
        }
        chestMenus.open(p, page, pageNo);
    }

    /** 重载配置。返回 null 表示 config.yml 读不了，旧配置保持不变。 */
    public Registry reload() {
        for (String d : DEFAULTS) {
            files.saveDefault(d);
        }
        Registry reg = Registry.load(files, getLogger());
        if (reg == null) {
            return null;
        }
        registry = reg;
        lang = loadLang(reg);
        fights.settings(reg.settings);
        fishing.resetAfk();
        skillApi.reset();
        panels.reload();
        return reg;
    }

    /** 咬钩提示：动作栏 + 提示音 + HUD 中间的「有鱼咬钩」（1.5 秒后消失）。 */
    public void biteAlert(final Player p) {
        p.spigot().sendMessage(ChatMessageType.ACTION_BAR,
                TextComponent.fromLegacyText(lang.get("Actionbar.Bite")));
        Fx.self(p, "BLOCK_NOTE_PLING", 0.8f, 1.6f);
        if (hud == null || !registry.settings.shadowUiHud) {
            return;
        }
        try {
            if (!hud.supports(p)) {
                return;
            }
            PanelTheme t = panels.theme();
            JsonObject o = HudView.bite(lang, t.textures(), t.texture(""), t.color("hudText"));
            if (!hud.upsert(p, o)) {
                return;
            }
        } catch (RuntimeException | LinkageError e) {
            return;
        }
        BukkitTask old = biteTasks.put(p.getUniqueId(), Bukkit.getScheduler().runTaskLater(this, new Runnable() {
            @Override
            public void run() {
                biteTasks.remove(p.getUniqueId());
                removeBite(p);
            }
        }, 30L));
        if (old != null) {
            old.cancel();
        }
    }

    public void clearBite(Player p) {
        BukkitTask t = biteTasks.remove(p.getUniqueId());
        if (t != null) {
            t.cancel();
            removeBite(p);
        }
    }

    private void removeBite(Player p) {
        if (hud == null || !p.isOnline()) {
            return;
        }
        try {
            hud.remove(p, HudView.BITE_ID);
        } catch (RuntimeException | LinkageError ignored) {
            // 客户端走了
        }
    }

    public void quit(Player p) {
        BukkitTask t = biteTasks.remove(p.getUniqueId());
        if (t != null) {
            t.cancel();
        }
        if (panels != null) {
            panels.quit(p);
        }
    }

    // ------------------------------------------------------------------ PAPI

    /** %dreamfish_xxx% / %shadowfish_xxx%：level exp exp_next total_caught species species_total caught_<id> bait。 */
    String placeholder(OfflinePlayer op, String params) {
        if (op == null || params == null) {
            return "";
        }
        Player online = op.getPlayer();
        PlayerData d = online != null ? players.get(online) : null;
        if (d == null) {
            return "";
        }
        String key = params.toLowerCase(Locale.ROOT);
        Registry reg = registry;
        switch (key) {
            case "level":
                return String.valueOf(d.level);
            case "exp":
                return Sizes.money(Sizes.round(d.exp, 1));
            case "exp_next": {
                double need = reg.curve.need(d.level);
                return need <= 0 ? "MAX" : Sizes.money(need);
            }
            case "total_caught":
                return String.valueOf(d.totalCaught);
            case "species":
                return String.valueOf(fishing.species(d));
            case "species_total":
                return String.valueOf(reg.speciesTotal());
            case "bait": {
                String id = d.hookedBait;
                BaitEntry b = id == null ? null : reg.baits.get(id);
                return b == null ? "" : FishingService.strip(b.name);
            }
            default:
                if (key.startsWith("caught_")) {
                    String id = params.substring(7);
                    FishEntry f = reg.fish.get(id);
                    return String.valueOf(d.count(f == null ? id : f.id));
                }
                return null;
        }
    }
}
