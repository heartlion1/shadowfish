package com.heartlion.shadowfish.plugin.command;

import com.heartlion.shadowfish.core.model.BaitEntry;
import com.heartlion.shadowfish.core.storage.PlayerData;
import com.heartlion.shadowfish.plugin.Lang;
import com.heartlion.shadowfish.plugin.ShadowFishPlugin;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

/** /bait use &lt;饵&gt; | list | load &lt;玩家&gt; &lt;饵&gt; [数量]（load 沿用 DreamFish，控制台和 BetonQuest 可用）。 */
public final class BaitCommand implements TabExecutor {
    private final ShadowFishPlugin plugin;

    public BaitCommand(ShadowFishPlugin plugin) {
        this.plugin = plugin;
    }

    private Lang lang() {
        return plugin.lang();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "list" : args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("load")) {
            if (!sender.hasPermission("dreamfish.command.load")) {
                lang().send(sender, "Permission.No_Permission");
                return true;
            }
            if (args.length < 3) {
                lang().send(sender, "Argument.Usage", "usage", "/" + label + " load <玩家> <饵> [数量]");
                return true;
            }
            return FishCommand.giveBait(plugin, sender, args[1], args[2], args.length > 3 ? args[3] : null);
        }
        if (!(sender instanceof Player)) {
            lang().send(sender, "Command.Player_Only");
            return true;
        }
        if (!sender.hasPermission("dreamfish.command.bait")) {
            lang().send(sender, "Permission.No_Permission");
            return true;
        }
        Player p = (Player) sender;
        PlayerData d = plugin.players().get(p);
        if (d == null) {
            return true;
        }
        if (sub.equals("use")) {
            if (args.length < 2) {
                lang().send(sender, "Argument.Usage", "usage", "/" + label + " use <饵>");
                return true;
            }
            BaitEntry b = Args.bait(plugin.registry(), args[1]);
            if (b == null) {
                lang().send(sender, "Argument.Bait_Not_Found", "bait", args[1]);
                return true;
            }
            String problem = plugin.fishing().baitProblem(p, b, d.level);
            if (problem != null) {
                lang().send(p, problem, "bait", b.name, "level", b.requirement.level);
                return true;
            }
            synchronized (d) {
                d.hookedBait = b.id;
            }
            d.markDirty();
            lang().send(p, "List.Bait_Selected", "bait", b.name);
            return true;
        }
        StringBuilder sb = new StringBuilder();
        Map<BaitEntry, Integer> have = new com.heartlion.shadowfish.plugin.menu.MenuSupport(plugin).baitsInInventory(p);
        for (Map.Entry<BaitEntry, Integer> e : have.entrySet()) {
            if (sb.length() > 0) {
                sb.append("§7，");
            }
            sb.append(e.getKey().name).append(" §7x").append(e.getValue());
        }
        BaitEntry cur = d.hookedBait == null ? null : plugin.registry().baits.get(d.hookedBait);
        lang().send(p, "List.Bait_Inventory", "baits", sb.length() == 0 ? "§7无" : sb.toString(), "bait",
                cur == null ? "§7自动" : cur.name);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return Args.match(args[0], Arrays.asList("use", "list", "load"));
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("use")) {
            return Args.match(args[1], plugin.registry().baits.keySet());
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("load")) {
            return Args.players(args[1]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("load")) {
            return Args.match(args[2], plugin.registry().baits.keySet());
        }
        return Collections.emptyList();
    }
}
