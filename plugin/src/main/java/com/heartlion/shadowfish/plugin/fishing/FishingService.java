package com.heartlion.shadowfish.plugin.fishing;

import com.heartlion.shadowfish.core.config.FishSettings;
import com.heartlion.shadowfish.core.logic.AntiAfk;
import com.heartlion.shadowfish.core.logic.FightSim;
import com.heartlion.shadowfish.core.logic.LevelCurve;
import com.heartlion.shadowfish.core.logic.Roller;
import com.heartlion.shadowfish.core.logic.Sizes;
import com.heartlion.shadowfish.core.model.BaitEntry;
import com.heartlion.shadowfish.core.model.FishEntry;
import com.heartlion.shadowfish.core.storage.PlayerData;
import com.heartlion.shadowfish.core.text.Template;
import com.heartlion.shadowfish.plugin.Items;
import com.heartlion.shadowfish.plugin.Lang;
import com.heartlion.shadowfish.plugin.Registry;
import com.heartlion.shadowfish.plugin.ShadowFishPlugin;
import com.heartlion.shadowfish.plugin.fight.FightManager;
import com.heartlion.shadowfish.plugin.fight.FightSession;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/**
 * 钓鱼主流程：抛竿挂饵 → 咬钩 → 收竿判定（防挂机、抽鱼、成功率）→ 拟真搏鱼或直接判定 → 钓获链。
 * 原版的钓鱼掉落一律取消（钓鱼不产出任何战斗材料）。
 */
public final class FishingService {
    /** 一竿的状态（抛竿时建立）。 */
    static final class Cast {
        String bait;
        boolean consumed;
    }

    private final ShadowFishPlugin plugin;
    private final Random random = new Random();
    private final Map<UUID, Cast> casts = new ConcurrentHashMap<UUID, Cast>();
    private final Map<UUID, AntiAfk> afk = new ConcurrentHashMap<UUID, AntiAfk>();
    private final Map<UUID, Long> quiet = new ConcurrentHashMap<UUID, Long>();

    public FishingService(ShadowFishPlugin plugin) {
        this.plugin = plugin;
    }

    private Registry reg() {
        return plugin.registry();
    }

    private Lang lang() {
        return plugin.lang();
    }

    private FishSettings s() {
        return reg().settings;
    }

    /** 同一条提示 3 秒内只发一次。 */
    private void tell(Player p, String key, Object... kv) {
        Long last = quiet.get(p.getUniqueId());
        long now = System.currentTimeMillis();
        String tag = key.hashCode() + "";
        if (last != null && now - last < 3000 && tag.equals(lastKey.get(p.getUniqueId()))) {
            return;
        }
        quiet.put(p.getUniqueId(), now);
        lastKey.put(p.getUniqueId(), tag);
        lang().send(p, key, kv);
    }

    private final Map<UUID, String> lastKey = new ConcurrentHashMap<UUID, String>();

    public void forget(Player p) {
        casts.remove(p.getUniqueId());
        afk.remove(p.getUniqueId());
        quiet.remove(p.getUniqueId());
        lastKey.remove(p.getUniqueId());
    }

    public void resetAfk() {
        afk.clear();
    }

    AntiAfk afk(Player p) {
        AntiAfk a = afk.get(p.getUniqueId());
        if (a == null) {
            a = new AntiAfk(s().afkMinMove, s().afkMinRotate, s().afkMaxIdleCasts);
            afk.put(p.getUniqueId(), a);
        }
        return a;
    }

    public AntiAfk afkState(Player p) {
        return afk(p);
    }

    static AntiAfk.Snap snap(Player p) {
        Location l = p.getLocation();
        return new AntiAfk.Snap(l.getWorld() == null ? null : l.getWorld().getName(), l.getX(), l.getY(), l.getZ(),
                l.getYaw(), l.getPitch());
    }

    // ------------------------------------------------------------------ 饵

    /** 背包里这种饵有几个。 */
    public int countBait(Player p, String baitId) {
        int n = 0;
        for (ItemStack it : p.getInventory().getStorageContents()) {
            BaitEntry b = Items.baitOf(it, reg());
            if (b != null && b.id.equals(baitId)) {
                n += it.getAmount();
            }
        }
        ItemStack off = p.getInventory().getItemInOffHand();
        BaitEntry b = Items.baitOf(off, reg());
        if (b != null && b.id.equals(baitId)) {
            n += off.getAmount();
        }
        return n;
    }

    /** 从背包拿走 amount 个这种饵，返回实际拿走几个。 */
    public int takeBait(Player p, String baitId, int amount) {
        PlayerInventory inv = p.getInventory();
        int left = amount;
        ItemStack[] contents = inv.getStorageContents();
        for (int i = 0; i < contents.length && left > 0; i++) {
            ItemStack it = contents[i];
            BaitEntry b = Items.baitOf(it, reg());
            if (b == null || !b.id.equals(baitId)) {
                continue;
            }
            int take = Math.min(left, it.getAmount());
            left -= take;
            if (take >= it.getAmount()) {
                contents[i] = null;
            } else {
                it.setAmount(it.getAmount() - take);
            }
        }
        inv.setStorageContents(contents);
        if (left > 0) {
            ItemStack off = inv.getItemInOffHand();
            BaitEntry b = Items.baitOf(off, reg());
            if (b != null && b.id.equals(baitId)) {
                int take = Math.min(left, off.getAmount());
                left -= take;
                if (take >= off.getAmount()) {
                    inv.setItemInOffHand(null);
                } else {
                    off.setAmount(off.getAmount() - take);
                }
            }
        }
        return amount - left;
    }

    /** 能不能用这种饵；不能时返回要发的文案键。 */
    public String baitProblem(Player p, BaitEntry b, int level) {
        if (!b.requirement.levelOk(level)) {
            return "Fishing.Bait_Level";
        }
        if (b.requirement.permission != null && !p.hasPermission(b.requirement.permission)) {
            return "Fishing.Bait_Permission";
        }
        return null;
    }

    /** 选这一竿挂的饵：玩家指定的 → 上次用的 → 背包里第一种能用的。 */
    String chooseBait(Player p, PlayerData d) {
        Map<String, Integer> have = new HashMap<String, Integer>();
        java.util.List<String> order = new java.util.ArrayList<String>();
        ItemStack[] all = p.getInventory().getStorageContents();
        for (ItemStack it : all) {
            BaitEntry b = Items.baitOf(it, reg());
            if (b == null) {
                continue;
            }
            if (!have.containsKey(b.id)) {
                order.add(b.id);
                have.put(b.id, 0);
            }
            have.put(b.id, have.get(b.id) + it.getAmount());
        }
        BaitEntry offBait = Items.baitOf(p.getInventory().getItemInOffHand(), reg());
        if (offBait != null && !have.containsKey(offBait.id)) {
            order.add(0, offBait.id);
            have.put(offBait.id, 1);
        }
        String[] prefer = s().autoHook ? new String[]{d.hookedBait, d.lastBait} : new String[]{d.hookedBait};
        for (String id : prefer) {
            if (id != null && have.containsKey(id)) {
                BaitEntry b = reg().baits.get(id);
                if (b != null && baitProblem(p, b, d.level) == null) {
                    return id;
                }
            }
        }
        if (!s().autoHook) {
            return null;
        }
        String firstProblem = null;
        BaitEntry firstBad = null;
        for (String id : order) {
            BaitEntry b = reg().baits.get(id);
            if (b == null) {
                continue;
            }
            String problem = baitProblem(p, b, d.level);
            if (problem == null) {
                return id;
            }
            if (firstProblem == null) {
                firstProblem = problem;
                firstBad = b;
            }
        }
        if (firstBad != null) {
            tell(p, firstProblem, "bait", firstBad.name, "level", firstBad.requirement.level);
        }
        return null;
    }

    // ------------------------------------------------------------------ 事件

    public void onCast(Player p) {
        PlayerData d = plugin.players().get(p);
        if (d == null) {
            return;
        }
        afk(p).onCast(snap(p));
        Cast c = new Cast();
        c.bait = chooseBait(p, d);
        casts.put(p.getUniqueId(), c);
        if (c.bait == null) {
            tell(p, "Fishing.No_Bait");
            return;
        }
        if (!c.bait.equals(d.hookedBait)) {
            d.hookedBait = c.bait;
            d.markDirty();
            BaitEntry b = reg().baits.get(c.bait);
            lang().send(p, "Fishing.Bait_Hooked", "bait", b == null ? c.bait : b.name);
        }
    }

    /** 咬钩：提示；Check_On_Catch=false 时这时扣饵；开了自动收竿就下一刻替玩家收。 */
    public void onBite(final Player p, final FishHook hook) {
        Cast c = casts.get(p.getUniqueId());
        if (c == null || c.bait == null) {
            return;
        }
        if (!s().checkOnCatch && !c.consumed) {
            c.consumed = takeBait(p, c.bait, 1) > 0;
        }
        plugin.biteAlert(p);
        if (s().autoCatch) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (p.isOnline() && hook.isValid() && !plugin.fights().fighting(p)) {
                    onCatch(p, hook);
                }
            });
        }
    }

    /**
     * 收竿时鱼正在咬钩（CAUGHT_FISH，事件已经被取消，原版掉落不会出）。
     * 不进入搏鱼的结局都要把鱼钩收掉。
     */
    public void onCatch(Player p, FishHook hook) {
        plugin.clearBite(p);
        PlayerData d = plugin.players().get(p);
        Cast c = casts.remove(p.getUniqueId());
        if (d == null || c == null || c.bait == null) {
            hook.remove();
            if (c != null && c.bait == null) {
                tell(p, "Fishing.No_Bait");
            }
            return;
        }
        FishSettings s = s();
        if (s.antiAfk && !afk(p).onCatch(snap(p))) {
            hook.remove();
            tell(p, "Fishing.Afk");
            return;
        }
        if (afkByPlaceholder(p)) {
            hook.remove();
            tell(p, "Fishing.Afk");
            return;
        }
        if (!c.consumed && countBait(p, c.bait) <= 0) {
            hook.remove();
            tell(p, "Fishing.No_Bait");
            return;
        }
        double efficiency = LevelCurve.bonus(d.level, s.maxBonusEfficiency, s.levelBonusEfficiency);
        Roller.Roll roll = Roller.roll(reg().fish.values(), c.bait, d.level, s.treasureReplaceFish, efficiency, random);
        BaitEntry bait = reg().baits.get(c.bait);
        if (roll.entry == null) {
            hook.remove();
            tell(p, "Fishing.Nothing_Bites", "bait", bait == null ? c.bait : bait.name);
            return;
        }
        if (!s.checkOnCatch && !c.consumed) {
            c.consumed = takeBait(p, c.bait, 1) > 0;
        }
        FishEntry f = roll.entry;
        if (!roll.success) {
            hook.remove();
            lang().send(p, "Fishing.Missed", "fish", f.name);
            Fx.self(p, "ENTITY_VILLAGER_NO", 0.4f, 1.2f);
            return;
        }
        if (s.realistic && !f.junk) {
            lang().send(p, "Fishing.Fight_Start", "fish", f.name);
            Fx.play(hook.getLocation(), s.effectRange, "ENTITY_BOBBER_SPLASH", 1f, 0.8f);
            plugin.fights().start(p, hook, f, c.bait, d.level);
            return;
        }
        hook.remove();
        caught(p, d, f, c.bait, !c.consumed);
    }

    /** 搏鱼结束。 */
    public void onFightEnd(FightSession fs, FightSim.Outcome o) {
        Player p = fs.player;
        PlayerData d = plugin.players().get(p);
        if (d == null) {
            return;
        }
        switch (o) {
            case CATCH:
                boolean takeBait = s().checkOnCatch;
                caught(p, d, fs.entry, fs.baitId, takeBait);
                break;
            case BREAK:
                lang().send(p, "Fishing.Line_Broken", "fish", fs.entry.name);
                Fx.self(p, "ENTITY_ITEM_BREAK", 0.8f, 1.0f);
                break;
            case TIMEOUT:
                lang().send(p, "Fishing.Timeout", "fish", fs.entry.name);
                break;
            default:
                lang().send(p, "Fishing.Escaped", "fish", fs.entry.name);
                Fx.play(p.getLocation(), s().effectRange, "ENTITY_GENERIC_SPLASH", 0.6f, 1.0f);
                break;
        }
    }

    private boolean afkByPlaceholder(Player p) {
        String ph = s().afkPlaceholder;
        if (ph == null || ph.trim().isEmpty() || !plugin.papi()) {
            return false;
        }
        try {
            String v = com.heartlion.shadowfish.plugin.hook.PapiExpansion.apply(p, ph);
            return v != null && v.trim().equalsIgnoreCase(s().afkPlaceholderValue);
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    private void caught(Player p, PlayerData d, FishEntry f, String baitId, boolean takeBaitNow) {
        if (f.requirement.permission != null && !p.hasPermission(f.requirement.permission)) {
            lang().send(p, "Fishing.No_Permission_Fish", "fish", f.name);
            return;
        }
        if (takeBaitNow && baitId != null && takeBait(p, baitId, 1) <= 0) {
            tell(p, "Fishing.No_Bait");
            return;
        }
        give(p, d, f, baitId);
    }

    /**
     * 钓获链（开发计划 §4.1 第 3 步）：物品进背包（满了掉脚下）→ 经验和升级 → 图鉴 → Messages → Commands → 外部经验。
     * 测试指令 /dreamfish test catch 也走这里。
     */
    public void give(Player p, PlayerData d, FishEntry f, String baitId) {
        FishSettings s = s();
        double length = 0;
        double weight = 0;
        if (!f.junk && f.averageLength > 0) {
            double[] lw = Sizes.roll(f.averageLength, f.averageWeight, random);
            length = lw[0];
            weight = lw[1];
        }
        ItemStack item = Items.fish(f, length, weight, 1, lang(), s.currency);
        Map<Integer, ItemStack> left = p.getInventory().addItem(item);
        if (!left.isEmpty()) {
            for (ItemStack it : left.values()) {
                p.getWorld().dropItem(p.getLocation(), it);
            }
            lang().send(p, "Fishing.Inventory_Full", "fish", f.name);
        }
        int oldLevel = d.level;
        LevelCurve.State st = reg().curve.add(d.level, d.exp, f.exp);
        boolean first;
        synchronized (d) {
            d.level = st.level;
            d.exp = st.exp;
            if (baitId != null) {
                d.lastBait = baitId;
            }
        }
        first = d.recordCatch(f.id, System.currentTimeMillis());
        d.markDirty();
        String len = Sizes.money(Sizes.round(length, 1));
        String wt = Sizes.money(Sizes.round(weight, 2));
        Map<String, String> vars = Lang.vars("player", p.getName(), "fish", f.name, "id", f.id, "length", len,
                "weight", wt, "exp", Sizes.money(f.exp), "price", Sizes.money(f.price), "currency", s.currency,
                "level", st.level);
        lang().send(p, f.junk ? "Fishing.Junk" : "Fishing.Caught", "fish", f.name, "length", len, "weight", wt,
                "exp", Sizes.money(f.exp));
        if (!f.junk) {
            p.sendTitle(lang().get("Title.Caught", "fish", f.name),
                    length > 0 ? lang().get("Title.Caught_Sub", "length", len, "weight", wt) : "", 5, 30, 10);
        }
        if (first && !f.junk) {
            lang().send(p, "Fishing.New_Species", "fish", f.name, "species", species(d), "species_total",
                    reg().speciesTotal());
        }
        if (st.level > oldLevel) {
            lang().send(p, "Fishing.Level_Up", "level", st.level);
            Fx.self(p, "ENTITY_PLAYER_LEVELUP", 0.8f, 1.0f);
        } else {
            Fx.self(p, "ENTITY_EXPERIENCE_ORB_PICKUP", 0.6f, 1.2f);
        }
        Fx.particle(p.getLocation().add(0, 1, 0), s.effectRange, Particle.VILLAGER_HAPPY, 6, 0.4, 0);
        for (String m : f.messages) {
            p.sendMessage(lang().format(m.replace("<player>", p.getName()), vars));
        }
        for (String cmd : f.commands) {
            String line = cmd.replace("<player>", p.getName()).replace("{player}", p.getName())
                    .replace("%player%", p.getName()).replace("{fish}", f.id).trim();
            if (line.startsWith("/")) {
                line = line.substring(1);
            }
            if (line.isEmpty()) {
                continue;
            }
            try {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), line);
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.WARNING, "条目 " + f.id + " 的命令执行出错：" + line, e);
            }
        }
        if (s.supportSkillApi) {
            plugin.skillApi().give(p, f.exp * s.supportSkillApiMultiplier);
        }
    }

    /** 钓到过的鱼种数（不算杂物、只算现在还在配置里的）。 */
    public int species(PlayerData d) {
        int n = 0;
        synchronized (d) {
            for (Map.Entry<String, PlayerData.Catch> e : d.catches.entrySet()) {
                FishEntry f = reg().fish.get(e.getKey());
                if (f != null && !f.junk && e.getValue().count > 0) {
                    n++;
                }
            }
        }
        return n;
    }

    public static String strip(String s) {
        return Template.strip(Template.color(s));
    }
}
