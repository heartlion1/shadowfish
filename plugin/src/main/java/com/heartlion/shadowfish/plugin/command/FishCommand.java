package com.heartlion.shadowfish.plugin.command;

import com.heartlion.shadowfish.core.config.FishSettings;
import com.heartlion.shadowfish.core.logic.AntiAfk;
import com.heartlion.shadowfish.core.logic.LevelCurve;
import com.heartlion.shadowfish.core.logic.Roller;
import com.heartlion.shadowfish.core.logic.Sizes;
import com.heartlion.shadowfish.core.model.BaitEntry;
import com.heartlion.shadowfish.core.model.FishEntry;
import com.heartlion.shadowfish.core.storage.PlayerData;
import com.heartlion.shadowfish.plugin.Lang;
import com.heartlion.shadowfish.plugin.Registry;
import com.heartlion.shadowfish.plugin.ShadowFishPlugin;
import com.heartlion.shadowfish.plugin.menu.Page;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

/**
 * /shadowfish（别名 /dreamfish、/sfish）。指令名和权限节点沿用 DreamFish，BetonQuest 里的 sudo dreamfish … 不用改。
 */
public final class FishCommand implements TabExecutor {
    private static final List<String> SUBS = Arrays.asList("menu", "help", "stats", "list", "load", "level", "exp",
            "reload", "test", "about");

    private final ShadowFishPlugin plugin;
    private final Random random = new Random();

    public FishCommand(ShadowFishPlugin plugin) {
        this.plugin = plugin;
    }

    private Lang lang() {
        return plugin.lang();
    }

    private Registry reg() {
        return plugin.registry();
    }

    private boolean perm(CommandSender s, String node) {
        if (s.hasPermission("dreamfish.command." + node)) {
            return true;
        }
        lang().send(s, "Permission.No_Permission");
        return false;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "menu" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "menu":
            case "open":
                return menu(sender, args);
            case "help":
                if (perm(sender, "help")) {
                    for (String line : lang().list("Help", "label", label)) {
                        sender.sendMessage(line);
                    }
                }
                return true;
            case "about":
                sender.sendMessage("§bShadowFish §f" + plugin.getDescription().getVersion()
                        + " §7— 和风像素钓鱼，ShadowUI 前置");
                return true;
            case "stats":
                return stats(sender, args);
            case "list":
                return list(sender, args);
            case "load":
                return load(sender, args, label);
            case "level":
            case "exp":
                return levelExp(sender, args, sub, label);
            case "reload":
                return reload(sender);
            case "test":
                return test(sender, args, label);
            default:
                lang().send(sender, "Command.Unknown", "label", label);
                return true;
        }
    }

    private boolean menu(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            lang().send(sender, "Command.Player_Only");
            return true;
        }
        if (!perm(sender, "menu")) {
            return true;
        }
        Page page = args.length > 1 ? Page.parse(args[1]) : Page.MAIN;
        plugin.openMenu((Player) sender, page == null ? Page.MAIN : page, 0);
        return true;
    }

    private boolean stats(CommandSender sender, String[] args) {
        if (!perm(sender, "stats")) {
            return true;
        }
        Player target;
        if (args.length > 1) {
            if (!sender.hasPermission("dreamfish.command.stats.other")) {
                lang().send(sender, "Permission.No_Permission");
                return true;
            }
            target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                lang().send(sender, "Argument.Player_Not_Found", "player", args[1]);
                return true;
            }
        } else if (sender instanceof Player) {
            target = (Player) sender;
        } else {
            lang().send(sender, "Command.Player_Only");
            return true;
        }
        PlayerData d = plugin.players().get(target);
        if (d == null) {
            lang().send(sender, "Argument.Player_Not_Found", "player", target.getName());
            return true;
        }
        sender.sendMessage("§b§l" + target.getName());
        for (String line : lang().list("Player.Lines", vars(target.getName(), d))) {
            sender.sendMessage(line);
        }
        return true;
    }

    private Object[] vars(String name, PlayerData d) {
        FishSettings s = reg().settings;
        double need = reg().curve.need(d.level);
        String bait = "无";
        if (d.hookedBait != null) {
            BaitEntry b = reg().baits.get(d.hookedBait);
            bait = b == null ? d.hookedBait : b.name;
        }
        return new Object[]{"player", name, "level", d.level, "max_level", s.maxLevel,
            "exp", Sizes.money(Sizes.round(d.exp, 1)), "need", need <= 0 ? "MAX" : Sizes.money(need),
            "total", d.totalCaught, "species", plugin.fishing().species(d), "species_total", reg().speciesTotal(),
            "bait", bait,
            "efficiency", Sizes.money(Sizes.round(LevelCurve.bonus(d.level, s.maxBonusEfficiency,
                    s.levelBonusEfficiency), 1)),
            "endurance", Sizes.money(Sizes.round(LevelCurve.bonus(d.level, s.maxBonusEndurance,
                    s.levelBonusEndurance), 1)),
            "speed", Sizes.money(Sizes.round(LevelCurve.bonus(d.level, s.maxBonusSpeed, s.levelBonusSpeed), 1)),
            "currency", s.currency};
    }

    private boolean list(CommandSender sender, String[] args) {
        if (!perm(sender, "list")) {
            return true;
        }
        String what = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "fish";
        String cur = reg().settings.currency;
        if (what.startsWith("b")) {
            lang().send(sender, "List.Header_Bait", "count", reg().baits.size());
            for (BaitEntry b : reg().baits.values()) {
                lang().send(sender, "List.Line_Bait", "id", b.id, "name", b.name, "level",
                        Math.max(1, b.requirement.level), "price", Sizes.money(b.price), "currency", cur);
            }
        } else {
            lang().send(sender, "List.Header_Fish", "count", reg().fish.size());
            for (FishEntry f : reg().fish.values()) {
                lang().send(sender, "List.Line_Fish", "id", f.id, "name", f.name, "level",
                        Math.max(1, f.requirement.level), "price", Sizes.money(f.price), "currency", cur,
                        "baits", reg().baitNames(f));
            }
        }
        return true;
    }

    /** load &lt;玩家&gt; &lt;饵&gt; [数量]：直接给饵（BetonQuest / 任务奖励用）。 */
    static boolean giveBait(ShadowFishPlugin plugin, CommandSender sender, String playerName, String baitName,
                            String amountText) {
        Lang lang = plugin.lang();
        Player target = Bukkit.getPlayerExact(playerName);
        if (target == null) {
            lang.send(sender, "Argument.Player_Not_Found", "player", playerName);
            return true;
        }
        BaitEntry b = Args.bait(plugin.registry(), baitName);
        if (b == null) {
            lang.send(sender, "Argument.Bait_Not_Found", "bait", baitName);
            return true;
        }
        int amount = 1;
        if (amountText != null) {
            Integer n = Args.integer(amountText);
            if (n == null || n <= 0 || n > 2304) {
                lang.send(sender, "Argument.Number", "value", amountText);
                return true;
            }
            amount = n;
        }
        int left = amount;
        while (left > 0) {
            int n = Math.min(64, left);
            for (org.bukkit.inventory.ItemStack rest : target.getInventory()
                    .addItem(plugin.sell().baitItem(b, n)).values()) {
                target.getWorld().dropItem(target.getLocation(), rest);
            }
            left -= n;
        }
        lang.send(sender, "Command.Load_Bait", "player", target.getName(), "amount", amount, "bait", b.name);
        return true;
    }

    private boolean load(CommandSender sender, String[] args, String label) {
        if (!perm(sender, "load")) {
            return true;
        }
        if (args.length < 3) {
            lang().send(sender, "Argument.Usage", "usage", "/" + label + " load <玩家> <饵> [数量]");
            return true;
        }
        return giveBait(plugin, sender, args[1], args[2], args.length > 3 ? args[3] : null);
    }

    private boolean levelExp(final CommandSender sender, String[] args, final String sub, String label) {
        if (!perm(sender, sub)) {
            return true;
        }
        if (args.length < 4) {
            lang().send(sender, "Argument.Usage", "usage", "/" + label + " " + sub + " set|add|take <玩家> <数值>");
            return true;
        }
        final String op = args[1].toLowerCase(Locale.ROOT);
        if (!op.equals("set") && !op.equals("add") && !op.equals("take")) {
            lang().send(sender, "Argument.Usage", "usage", "/" + label + " " + sub + " set|add|take <玩家> <数值>");
            return true;
        }
        final Double value = Args.number(args[3]);
        if (value == null || value < 0) {
            lang().send(sender, "Argument.Number", "value", args[3]);
            return true;
        }
        final OfflinePlayer target = Args.offline(args[2]);
        if (target == null) {
            lang().send(sender, "Argument.Player_Not_Found", "player", args[2]);
            return true;
        }
        Player online = target.getPlayer();
        if (online != null) {
            PlayerData d = plugin.players().get(online);
            if (d == null) {
                lang().send(sender, "Argument.Player_Not_Found", "player", args[2]);
                return true;
            }
            change(d, sub, op, value);
            report(sender, target.getName(), d);
            return true;
        }
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            final PlayerData d = plugin.players().getOrLoad(target);
            if (d == null) {
                return;
            }
            change(d, sub, op, value);
            plugin.players().saveNow(d);
            Bukkit.getScheduler().runTask(plugin, () -> report(sender, target.getName(), d));
        });
        return true;
    }

    private void change(PlayerData d, String sub, String op, double value) {
        LevelCurve curve = reg().curve;
        synchronized (d) {
            LevelCurve.State st;
            if (sub.equals("level")) {
                int v = (int) Math.round(value);
                int lv = op.equals("set") ? v : op.equals("add") ? d.level + v : d.level - v;
                st = curve.normalize(lv, op.equals("set") ? 0 : d.exp);
            } else if (op.equals("set")) {
                st = curve.normalize(d.level, value);
            } else {
                st = curve.add(d.level, d.exp, op.equals("add") ? value : -value);
            }
            d.level = st.level;
            d.exp = st.exp;
        }
        d.markDirty();
    }

    private void report(CommandSender sender, String name, PlayerData d) {
        double need = reg().curve.need(d.level);
        lang().send(sender, "Command.Exp_Set", "player", name, "level", d.level, "exp",
                Sizes.money(Sizes.round(d.exp, 1)), "need", need <= 0 ? "MAX" : Sizes.money(need));
    }

    private boolean reload(CommandSender sender) {
        if (!perm(sender, "reload")) {
            return true;
        }
        Registry r = plugin.reload();
        if (r == null) {
            sender.sendMessage("§c[ShadowFish] config.yml 读不了，继续用旧配置。详情看控制台。");
            return true;
        }
        lang().send(sender, "Command.Reload", "fish", r.fish.size(), "bait", r.baits.size());
        if (r.problems > 0) {
            lang().send(sender, "Command.Reload_Problems", "count", r.problems);
        }
        return true;
    }

    // ------------------------------------------------------------------ 测试服指令

    private boolean test(CommandSender sender, String[] args, String label) {
        if (!perm(sender, "test")) {
            return true;
        }
        if (!reg().settings.testCommands) {
            lang().send(sender, "Shadow.Test_Disabled");
            return true;
        }
        String warn = lang().get("Shadow.Test_Warning");
        String usage = "/" + label + " test catch <玩家> <鱼> | roll <玩家> [饵] [次数] | info <玩家>";
        if (args.length < 3) {
            sender.sendMessage(warn);
            lang().send(sender, "Argument.Usage", "usage", usage);
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[2]);
        if (target == null) {
            lang().send(sender, "Argument.Player_Not_Found", "player", args[2]);
            return true;
        }
        PlayerData d = plugin.players().get(target);
        if (d == null) {
            lang().send(sender, "Argument.Player_Not_Found", "player", args[2]);
            return true;
        }
        String what = args[1].toLowerCase(Locale.ROOT);
        if (what.equals("catch")) {
            if (args.length < 4) {
                lang().send(sender, "Argument.Usage", "usage", usage);
                return true;
            }
            FishEntry f = Args.fish(reg(), args[3]);
            if (f == null) {
                lang().send(sender, "Argument.Fish_Not_Found", "fish", args[3]);
                return true;
            }
            plugin.fishing().give(target, d, f, null);
            sender.sendMessage(warn + lang().get("Shadow.Test_Catch", "player", target.getName(), "fish", f.name));
            return true;
        }
        if (what.equals("roll")) {
            String baitId = d.hookedBait != null ? d.hookedBait : d.lastBait;
            if (args.length > 3) {
                BaitEntry b = Args.bait(reg(), args[3]);
                if (b == null) {
                    lang().send(sender, "Argument.Bait_Not_Found", "bait", args[3]);
                    return true;
                }
                baitId = b.id;
            }
            if (baitId == null) {
                lang().send(sender, "Argument.Bait_Not_Found", "bait", "-");
                return true;
            }
            int times = 1000;
            if (args.length > 4) {
                Integer n = Args.integer(args[4]);
                if (n == null || n <= 0 || n > 100000) {
                    lang().send(sender, "Argument.Number", "value", args[4]);
                    return true;
                }
                times = n;
            }
            FishSettings s = reg().settings;
            double eff = LevelCurve.bonus(d.level, s.maxBonusEfficiency, s.levelBonusEfficiency);
            Roller.Stats st = Roller.simulate(reg().fish.values(), baitId, d.level, s.treasureReplaceFish, eff,
                    times, random);
            BaitEntry b = reg().baits.get(baitId);
            sender.sendMessage(warn + lang().get("Shadow.Test_Roll", "player", target.getName(), "bait",
                    b == null ? baitId : b.name, "level", d.level, "times", times));
            List<Map.Entry<String, int[]>> rows = new ArrayList<Map.Entry<String, int[]>>(st.counts.entrySet());
            Collections.sort(rows, (x, y) -> Integer.compare(y.getValue()[0], x.getValue()[0]));
            for (Map.Entry<String, int[]> e : rows) {
                FishEntry f = reg().fish.get(e.getKey());
                int appeared = e.getValue()[0];
                int success = e.getValue()[1];
                lang().send(sender, "Shadow.Test_Roll_Line", "fish", f == null ? e.getKey() : f.name,
                        "appeared", appeared, "appear_rate", Sizes.money(Sizes.round(appeared * 100.0 / times, 1)),
                        "success", success, "success_rate",
                        Sizes.money(Sizes.round(appeared == 0 ? 0 : success * 100.0 / appeared, 1)));
            }
            if (st.none > 0) {
                lang().send(sender, "Shadow.Test_Roll_None", "none", st.none);
            }
            return true;
        }
        if (what.equals("info")) {
            AntiAfk a = plugin.fishing().afkState(target);
            FishSettings s = reg().settings;
            String state = !s.antiAfk ? "§7防挂机已关" : a.blocked() ? "§c现在钓不到鱼" : "§a正常";
            sender.sendMessage(warn + lang().get("Shadow.Test_Info", "player", target.getName(), "idle", a.idle(),
                    "max", s.afkMaxIdleCasts, "state", state));
            return true;
        }
        lang().send(sender, "Argument.Usage", "usage", usage);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return Args.match(args[0], SUBS);
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "menu":
                if (args.length == 2) {
                    List<String> keys = new ArrayList<String>();
                    for (Page p : Page.values()) {
                        keys.add(p.key);
                    }
                    return Args.match(args[1], keys);
                }
                break;
            case "list":
                return args.length == 2 ? Args.match(args[1], Arrays.asList("fish", "bait")) : null;
            case "stats":
                return args.length == 2 ? Args.players(args[1]) : Collections.<String>emptyList();
            case "load":
                if (args.length == 2) {
                    return Args.players(args[1]);
                }
                if (args.length == 3) {
                    return Args.match(args[2], reg().baits.keySet());
                }
                break;
            case "level":
            case "exp":
                if (args.length == 2) {
                    return Args.match(args[1], Arrays.asList("set", "add", "take"));
                }
                if (args.length == 3) {
                    return Args.players(args[2]);
                }
                break;
            case "test":
                if (args.length == 2) {
                    return Args.match(args[1], Arrays.asList("catch", "roll", "info"));
                }
                if (args.length == 3) {
                    return Args.players(args[2]);
                }
                if (args.length == 4 && args[1].equalsIgnoreCase("catch")) {
                    return Args.match(args[3], reg().fish.keySet());
                }
                if (args.length == 4 && args[1].equalsIgnoreCase("roll")) {
                    return Args.match(args[3], reg().baits.keySet());
                }
                break;
            default:
                break;
        }
        return Collections.emptyList();
    }
}
