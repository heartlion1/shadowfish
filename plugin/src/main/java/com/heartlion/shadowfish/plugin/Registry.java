package com.heartlion.shadowfish.plugin;

import com.heartlion.shadowfish.core.config.EntryParser;
import com.heartlion.shadowfish.core.config.FishSettings;
import com.heartlion.shadowfish.core.config.Node;
import com.heartlion.shadowfish.core.logic.LevelCurve;
import com.heartlion.shadowfish.core.model.BaitEntry;
import com.heartlion.shadowfish.core.model.FishEntry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;
import org.bukkit.Material;

/** 当前生效的配置：设置、鱼、饵、等级曲线。重载时整个换掉（不可变快照）。 */
public final class Registry {
    public final FishSettings settings;
    public final Map<String, FishEntry> fish;
    public final Map<String, BaitEntry> baits;
    public final LevelCurve curve;
    public final int problems;

    private Registry(FishSettings settings, Map<String, FishEntry> fish, Map<String, BaitEntry> baits, int problems) {
        this.settings = settings;
        this.fish = Collections.unmodifiableMap(fish);
        this.baits = Collections.unmodifiableMap(baits);
        this.curve = new LevelCurve(settings.expA, settings.expB, settings.expC, settings.maxLevel);
        this.problems = problems;
    }

    /** 用 1.12.2 的 Material 检查材料名。 */
    @SuppressWarnings("deprecation")
    static String checkMaterial(String name, short data) {
        if (name == null || name.isEmpty()) {
            return "没写 Material";
        }
        Material m = Material.matchMaterial(name);
        if (m == null) {
            try {
                m = Material.getMaterial(Integer.parseInt(name.trim()));
            } catch (NumberFormatException ignored) {
                m = null;
            }
        }
        if (m == null) {
            return "材料 " + name + " 在这个服务器版本里不存在";
        }
        return null;
    }

    @SuppressWarnings("deprecation")
    public static Material material(String name) {
        Material m = Material.matchMaterial(name);
        if (m == null) {
            try {
                m = Material.getMaterial(Integer.parseInt(name.trim()));
            } catch (NumberFormatException ignored) {
                m = null;
            }
        }
        return m == null ? Material.RAW_FISH : m;
    }

    /** 读设置、鱼、饵；问题写进控制台。config 读不出来（格式错误）时返回 null。 */
    public static Registry load(DataFiles files, Logger log) {
        Node config = files.load("Configuration/config.yml");
        if (config == null) {
            return null;
        }
        FishSettings s = FishSettings.parse(config);
        EntryParser parser = new EntryParser(Registry::checkMaterial, s.defaultExp, s.defaultPower, s.defaultMaxPower,
                s.junkTypes);
        int problems = 0;
        Map<String, FishEntry> fish = new LinkedHashMap<String, FishEntry>();
        Node fishNode = files.load("Configuration/fish.yml");
        if (fishNode == null) {
            problems++;
        } else {
            EntryParser.Result<FishEntry> r = parser.fish(fishNode);
            problems += report(log, "fish.yml", r.warnings, r.errors);
            fish.putAll(r.entries);
        }
        Map<String, BaitEntry> baits = new LinkedHashMap<String, BaitEntry>();
        Node baitNode = files.load("Configuration/bait.yml");
        if (baitNode == null) {
            problems++;
        } else {
            EntryParser.Result<BaitEntry> r = parser.baits(baitNode);
            problems += report(log, "bait.yml", r.warnings, r.errors);
            baits.putAll(r.entries);
        }
        EntryParser.addLiveBaits(baits, fish.values());
        // 鱼要的饵在 bait.yml 里找不到时提醒（多半是饵名写错了）
        List<String> missing = new ArrayList<String>();
        for (FishEntry f : fish.values()) {
            for (String b : f.baits.keySet()) {
                if (!baits.containsKey(b) && !missing.contains(b)) {
                    missing.add(b);
                }
            }
        }
        if (!missing.isEmpty()) {
            log.warning("fish.yml 里用到了 bait.yml 没有的饵：" + missing + "（挂不上这些饵，相关的鱼钓不到）");
            problems++;
        }
        if (s.autoCatchConfigured && s.autoCatch) {
            log.warning("Fishing.Enable_Auto_Catch 是 true：咬钩会自动收竿，挂机钓鱼更容易。开发计划要求关掉。");
        }
        return new Registry(s, fish, baits, problems);
    }

    private static int report(Logger log, String file, List<String> warnings, List<String> errors) {
        for (String w : warnings) {
            log.warning(file + "：" + w);
        }
        for (String e : errors) {
            log.severe(file + "：" + e);
        }
        return warnings.size() + errors.size();
    }

    /** 不算杂物的鱼种数（图鉴用）。 */
    public int speciesTotal() {
        int n = 0;
        for (FishEntry f : fish.values()) {
            if (!f.junk) {
                n++;
            }
        }
        return n;
    }

    /** 这条鱼挂哪些饵能钓到（显示用）。 */
    public String baitNames(FishEntry f) {
        StringBuilder sb = new StringBuilder();
        for (String id : f.baits.keySet()) {
            if (sb.length() > 0) {
                sb.append("、");
            }
            BaitEntry b = baits.get(id);
            sb.append(b == null ? id : b.name);
        }
        return sb.length() == 0 ? "无" : sb.toString();
    }
}
