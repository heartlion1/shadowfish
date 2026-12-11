package com.heartlion.shadowfish.core.config;

import com.heartlion.shadowfish.core.model.BaitChance;
import com.heartlion.shadowfish.core.model.BaitEntry;
import com.heartlion.shadowfish.core.model.FishEntry;
import com.heartlion.shadowfish.core.model.Requirement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 读 fish.yml / bait.yml（DreamFish 的格式）。
 * <ul>
 *   <li>不认识的键：跳过，记一条警告（条目 + 键名），条目照常加载；</li>
 *   <li>单个条目坏了（材料不存在、不是一个段落）：跳过这一条，记一条错误写明条目 id，其他照常。</li>
 * </ul>
 * 材料是否存在由插件层判断（core 不依赖 Bukkit），通过 {@link MaterialCheck} 传进来。
 */
public final class EntryParser {
    public interface MaterialCheck {
        /** 材料名能不能用；返回 null 表示能用，否则是错误说明。 */
        String check(String material, short data);
    }

    public static final Set<String> FISH_KEYS = new HashSet<String>(Arrays.asList(
            "Name", "Material", "Data", "Type", "Average_Length", "Average_Weight", "Price", "Exp", "Power",
            "Max_Power", "Bait", "Requirement", "As_Bait", "Buyable", "Shiny", "Unbreakable", "Flags", "Lores",
            "Messages", "Commands", "Biome", "Region"));
    public static final Set<String> BAIT_KEYS = new HashSet<String>(Arrays.asList(
            "Name", "Material", "Data", "Shiny", "Unbreakable", "Buyable", "Price", "Requirement", "Enchantment",
            "Enchantments", "Flags", "Lores"));
    private static final Set<String> FISH_MATERIALS = new HashSet<String>(Arrays.asList(
            "RAW_FISH", "COOKED_FISH", "COD", "SALMON", "TROPICAL_FISH", "PUFFERFISH"));

    /** 解析结果。 */
    public static final class Result<T> {
        public final Map<String, T> entries = new LinkedHashMap<String, T>();
        public final List<String> warnings = new ArrayList<String>();
        public final List<String> errors = new ArrayList<String>();
    }

    private final MaterialCheck materials;
    private final double defaultExp;
    private final double defaultPower;
    private final double defaultMaxPower;
    private final Set<String> junkTypes;

    public EntryParser(MaterialCheck materials, double defaultExp, double defaultPower, double defaultMaxPower,
                       Collection<String> junkTypes) {
        this.materials = materials;
        this.defaultExp = defaultExp;
        this.defaultPower = defaultPower;
        this.defaultMaxPower = defaultMaxPower;
        this.junkTypes = new HashSet<String>(junkTypes);
    }

    public Result<FishEntry> fish(Node root) {
        Result<FishEntry> r = new Result<FishEntry>();
        int order = 0;
        for (String id : root.keys()) {
            if (!root.isNode(id)) {
                r.errors.add("fish.yml 条目 " + id + " 不是一个段落，跳过");
                continue;
            }
            Node n = root.node(id);
            unknown(r.warnings, "fish.yml", id, n, FISH_KEYS);
            String material = n.string("Material", "RAW_FISH").trim().toUpperCase(Locale.ROOT);
            short data = (short) n.integer("Data", 0);
            String bad = materials.check(material, data);
            if (bad != null) {
                r.errors.add("fish.yml 条目 " + id + "：" + bad + "，跳过这一条");
                continue;
            }
            if (!n.has("Name")) {
                r.warnings.add("fish.yml 条目 " + id + " 没写 Name，显示名用条目 id");
            }
            Map<String, BaitChance> baits = new LinkedHashMap<String, BaitChance>();
            Node bn = n.node("Bait");
            for (String baitId : bn.keys()) {
                Node c = bn.node(baitId);
                baits.put(baitId, new BaitChance(Math.max(0, c.num("Possibility", 0)),
                        clamp(c.num("Success_Rate", 100), 0, 100)));
            }
            if (baits.isEmpty()) {
                r.warnings.add("fish.yml 条目 " + id + " 没有 Bait 段，挂什么饵都钓不到它");
            }
            if (!n.list("Region").isEmpty()) {
                r.warnings.add("fish.yml 条目 " + id + " 写了 Region，本插件不支持区域限制，已忽略");
            }
            String type = n.string("Type", "");
            boolean junk = junkTypes.contains(type.trim()) || !FISH_MATERIALS.contains(material);
            double power = n.num("Power", defaultPower);
            double maxPower = Math.max(power + 1, n.num("Max_Power", defaultMaxPower));
            r.entries.put(id, new FishEntry(id, n.string("Name", id), material, data, type,
                    Math.max(0, n.num("Average_Length", 0)), Math.max(0, n.num("Average_Weight", 0)),
                    Math.max(0, n.num("Price", 0)), Math.max(0, n.num("Exp", defaultExp)), power, maxPower,
                    baits, requirement(n), n.bool("As_Bait", false), n.bool("Buyable", false),
                    Math.max(0, n.num("Price", 0)), n.bool("Shiny", false), n.bool("Unbreakable", false),
                    n.list("Flags"), n.list("Lores"), n.list("Messages"), n.list("Commands"), junk, order++));
        }
        return r;
    }

    public Result<BaitEntry> baits(Node root) {
        Result<BaitEntry> r = new Result<BaitEntry>();
        int order = 0;
        for (String id : root.keys()) {
            if (!root.isNode(id)) {
                r.errors.add("bait.yml 条目 " + id + " 不是一个段落，跳过");
                continue;
            }
            Node n = root.node(id);
            unknown(r.warnings, "bait.yml", id, n, BAIT_KEYS);
            String material = n.string("Material", "WHEAT_SEEDS").trim().toUpperCase(Locale.ROOT);
            short data = (short) n.integer("Data", 0);
            String bad = materials.check(material, data);
            if (bad != null) {
                r.errors.add("bait.yml 条目 " + id + "：" + bad + "，跳过这一条");
                continue;
            }
            r.entries.put(id, new BaitEntry(id, n.string("Name", id), material, data, n.bool("Shiny", false),
                    n.bool("Unbreakable", false), n.bool("Buyable", false), Math.max(0, n.num("Price", 0)),
                    requirement(n), enchantments(n, id, r.warnings), n.list("Flags"), n.list("Lores"), false,
                    order++));
        }
        return r;
    }

    /** fish.yml 里 As_Bait 的鱼也是饵（活饵），id 用条目 id。和 bait.yml 重名时 bait.yml 优先。 */
    public static void addLiveBaits(Map<String, BaitEntry> baits, Collection<FishEntry> fish) {
        int order = baits.size();
        for (FishEntry f : fish) {
            if (f.asBait && !baits.containsKey(f.id)) {
                baits.put(f.id, new BaitEntry(f.id, f.name, f.material, f.data, f.shiny, f.unbreakable, f.buyable,
                        f.baitPrice, Requirement.NONE, new LinkedHashMap<String, Integer>(), f.flags, f.lores, true,
                        order++));
            }
        }
    }

    private static Requirement requirement(Node n) {
        String perm = n.string("Requirement.Permission", null);
        return new Requirement(Math.max(0, n.integer("Requirement.Level", 0)), Node.blank(perm) ? null : perm.trim());
    }

    /** Enchantment 写成列表「DURABILITY:1」或段落「DURABILITY: 1」都认。 */
    private static Map<String, Integer> enchantments(Node n, String id, List<String> warnings) {
        Map<String, Integer> out = new LinkedHashMap<String, Integer>();
        String key = n.has("Enchantment") ? "Enchantment" : "Enchantments";
        if (n.isNode(key)) {
            Node e = n.node(key);
            for (String k : e.keys()) {
                out.put(k.toUpperCase(Locale.ROOT), Math.max(1, e.integer(k, 1)));
            }
            return out;
        }
        for (String s : n.list(key)) {
            String[] parts = s.split("[:\\s]+");
            if (parts.length == 0 || parts[0].isEmpty()) {
                continue;
            }
            int lv = 1;
            if (parts.length > 1) {
                try {
                    lv = Integer.parseInt(parts[1]);
                } catch (NumberFormatException ex) {
                    warnings.add("bait.yml 条目 " + id + " 的附魔等级看不懂：" + s);
                }
            }
            out.put(parts[0].toUpperCase(Locale.ROOT), lv);
        }
        return out;
    }

    private static void unknown(List<String> warnings, String file, String id, Node n, Set<String> known) {
        List<String> extra = new ArrayList<String>();
        for (String k : n.keys()) {
            boolean ok = false;
            for (String kk : known) {
                if (kk.equalsIgnoreCase(k)) {
                    ok = true;
                    break;
                }
            }
            if (!ok) {
                extra.add(k);
            }
        }
        if (!extra.isEmpty()) {
            warnings.add(file + " 条目 " + id + " 有不认识的键 " + extra + "，已忽略");
        }
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
