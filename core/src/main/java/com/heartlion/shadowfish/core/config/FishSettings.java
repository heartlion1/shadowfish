package com.heartlion.shadowfish.core.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * config.yml 里 Configuration.* 的设置。键名照 DreamFish 计划写的段落；计划没写出的子键名是本插件定的，
 * 每个都有默认值，读不到就用默认值（见插件自带的 config.yml 注释）。新增的键都在 Configuration.Shadow 下。
 * 数据库口令只放在 {@link #dbPassword}，不进 toString、不进日志。
 */
public final class FishSettings {
    public enum InfoType { ACTIONBAR, BOSSBAR, NONE }

    public String locale = "zh";
    public String currency = "贝";
    public double effectRange = 16;

    // Database
    public String dbType = "SQLITE";
    public String serverId = "";
    public int saveSeconds = 300;
    public String dbHost = "localhost";
    public int dbPort = 3306;
    public String dbName = "minecraft";
    public String dbUser = "root";
    public String dbPassword = "";
    public String dbParams = "useUnicode=true&characterEncoding=utf8&useSSL=false";

    // Support
    public boolean supportSkillApi = false;
    public double supportSkillApiMultiplier = 1.0;

    // Menu：页 → 开关 / 权限（null 不限）
    public final Map<String, Boolean> menuEnabled = new LinkedHashMap<String, Boolean>();
    public final Map<String, String> menuPermission = new LinkedHashMap<String, String>();

    // Rod
    public double rodMaxTension = 100;
    public double rodPull = 12;
    public double rodReelSpeed = 1.0;

    // Bait
    public boolean autoHook = true;
    public boolean checkOnCatch = true;

    // Fish
    public double defaultPower = 20;
    public double defaultMaxPower = 100;
    public double defaultExp = 1;
    public String fishEntityType = "SQUID";
    public boolean showFishName = true;
    public boolean fishAggressive = true;
    public boolean fishClever = true;
    public double turnAroundChance = 10;
    public String formatName = "{fish}";

    public boolean treasureReplaceFish = true;

    // Fishing
    public boolean realistic = true;
    public boolean autoCatch = false;
    public boolean autoCatchConfigured = false;
    public int maxLevel = 30;
    public double maxBonusEfficiency = 20;
    public double maxBonusEndurance = 50;
    public double maxBonusSpeed = 50;
    public int levelBonusEfficiency = 30;
    public int levelBonusEndurance = 30;
    public int levelBonusSpeed = 30;
    public double expA = 2;
    public double expB = 10;
    public double expC = 40;
    public InfoType infoType = InfoType.ACTIONBAR;
    /** Fishing.Format_* 原样留着（键名去掉 Format_ 前缀）。 */
    public final Map<String, String> formats = new LinkedHashMap<String, String>();

    public String bossBarColor = "BLUE";
    public String bossBarStyle = "SOLID";

    // Shadow（本插件新增）
    public String sellCommand = "geco give {player} {amount}";
    public String economy = "vault";
    public String rounding = "FLOOR";
    public int roundingDigits = 0;
    public boolean logSales = true;
    public boolean testCommands = false;
    /** 卖鱼走 Vault（默认）还是执行 Sell_Command。 */
    public boolean sellByCommand() {
        return "command".equals(economy);
    }

    public double baitSellRatio = 0.5;
    public final List<String> junkTypes = new ArrayList<String>();
    public boolean antiAfk = true;
    public double afkMinMove = 0.3;
    public double afkMinRotate = 3.0;
    public int afkMaxIdleCasts = 5;
    public String afkPlaceholder = "";
    public String afkPlaceholderValue = "true";
    public boolean shadowUiMenu = true;
    public boolean shadowUiHud = true;
    public String panelTheme = "wafu";
    public boolean fightEntity = true;
    public int fightTimeoutSeconds = 60;
    public double fightStartDistance = 12;
    public boolean importDreamFish = true;

    public static FishSettings parse(Node root) {
        Node c = root.isNode("Configuration") ? root.node("Configuration") : root;
        FishSettings s = new FishSettings();
        s.locale = c.string("General.Locale", s.locale).trim();
        s.currency = c.string("Utility.Currency", s.currency);
        s.effectRange = c.num("Effect.Range", s.effectRange);

        Node d = c.node("Database");
        s.dbType = d.string("Server_Type", s.dbType).trim().toUpperCase(Locale.ROOT);
        s.serverId = d.string("Server_Identifier", s.serverId).trim();
        s.saveSeconds = Math.max(30, d.integer("Periode_Save", s.saveSeconds));
        s.dbHost = d.first(s.dbHost, "Client_Host", "Client_Address", "Client_IP");
        s.dbPort = (int) d.firstNum(s.dbPort, "Client_Port");
        s.dbName = d.first(s.dbName, "Client_Database", "Client_Name");
        s.dbUser = d.first(s.dbUser, "Client_Username", "Client_User");
        s.dbPassword = d.first(s.dbPassword, "Client_Password");
        s.dbParams = d.first(s.dbParams, "Client_Parameters", "Client_Params");

        Node sup = c.node("Support");
        s.supportSkillApi = sup.bool("Enable_SkillAPI", false);
        s.supportSkillApiMultiplier = sup.firstNum(1.0, "SkillAPI_Multiplier", "Multiplier_SkillAPI", "SkillAPI");

        Node m = c.node("Menu");
        for (String page : new String[]{"Main", "Player", "Career", "Guide", "Buy_Bait", "Sell_Bait", "Sell_Fish"}) {
            s.menuEnabled.put(page, m.bool("Enable_" + page, true));
            String perm = m.string("Permission_" + page, null);
            s.menuPermission.put(page, Node.blank(perm) ? null : perm.trim());
        }

        Node rod = c.node("Rod");
        s.rodMaxTension = Math.max(10, rod.firstNum(s.rodMaxTension, "Lures_Max_Tension", "Default_Max_Tension",
                "Max_Tension", "Default_Tension"));
        s.rodPull = Math.max(1, rod.firstNum(s.rodPull, "Default_Pull", "Pull", "Default_Power"));
        s.rodReelSpeed = Math.max(0.1, rod.firstNum(s.rodReelSpeed, "Default_Speed", "Reel_Speed", "Speed"));

        s.autoHook = c.bool("Bait.Enable_Auto_Hook", s.autoHook);
        s.checkOnCatch = c.bool("Bait.Enable_Check_On_Catch", s.checkOnCatch);

        Node f = c.node("Fish");
        s.defaultPower = f.num("Default_Power", s.defaultPower);
        s.defaultMaxPower = f.num("Default_Max_Power", s.defaultMaxPower);
        s.defaultExp = f.num("Default_Exp", s.defaultExp);
        s.fishEntityType = f.string("Default_Type", s.fishEntityType).trim().toUpperCase(Locale.ROOT);
        s.showFishName = f.bool("Enable_Name", s.showFishName);
        s.fishAggressive = f.bool("Enable_Aggresive", f.bool("Enable_Aggressive", s.fishAggressive));
        s.fishClever = f.bool("Enable_Clever", s.fishClever);
        s.turnAroundChance = f.num("Default_Chance_Turn_Around", s.turnAroundChance);
        s.formatName = f.string("Format_Name", s.formatName);

        s.treasureReplaceFish = c.bool("Treasure.Enable_Replace_Fish", s.treasureReplaceFish);

        Node fi = c.node("Fishing");
        s.realistic = fi.bool("Enable_Realistic", s.realistic);
        s.autoCatchConfigured = fi.bool("Enable_Auto_Catch", false);
        s.autoCatch = s.autoCatchConfigured;
        s.maxLevel = Math.max(1, fi.integer("Max_Level", s.maxLevel));
        s.maxBonusEfficiency = fi.num("Max_Bonus_Efficiency", s.maxBonusEfficiency);
        s.maxBonusEndurance = fi.firstNum(s.maxBonusEndurance, "Max_Bonus_Endurance", "Max_Bonus_Stamina");
        s.maxBonusSpeed = fi.num("Max_Bonus_Speed", s.maxBonusSpeed);
        s.levelBonusEfficiency = (int) fi.firstNum(s.maxLevel, "Level_Max_Bonus_Efficiency", "Max_Level_Efficiency");
        s.levelBonusEndurance = (int) fi.firstNum(s.maxLevel, "Level_Max_Bonus_Endurance", "Max_Level_Endurance",
                "Level_Max_Bonus_Stamina");
        s.levelBonusSpeed = (int) fi.firstNum(s.maxLevel, "Level_Max_Bonus_Speed", "Max_Level_Speed");
        s.expA = fi.num("Formula_Exp_A", s.expA);
        s.expB = fi.num("Formula_Exp_B", s.expB);
        s.expC = fi.num("Formula_Exp_C", s.expC);
        String it = fi.string("Information_Type", "ACTIONBAR").trim().toUpperCase(Locale.ROOT);
        s.infoType = it.contains("BOSS") ? InfoType.BOSSBAR : it.equals("NONE") || it.equals("FALSE")
                ? InfoType.NONE : InfoType.ACTIONBAR;
        for (String k : fi.keys()) {
            if (k.startsWith("Format_") && !fi.isNode(k)) {
                s.formats.put(k.substring("Format_".length()), fi.string(k, ""));
            }
        }

        Node bb = c.node("BossBar");
        s.bossBarColor = bb.first(s.bossBarColor, "Color", "Colour").trim().toUpperCase(Locale.ROOT);
        s.bossBarStyle = bb.first(s.bossBarStyle, "Style").trim().toUpperCase(Locale.ROOT);

        Node sh = c.node("Shadow");
        s.sellCommand = sh.string("Sell_Command", s.sellCommand);
        s.economy = sh.string("Economy", s.economy).trim().toLowerCase(Locale.ROOT);
        if (!s.economy.equals("command")) {
            s.economy = "vault"; // 只认 command，其他写法一律按 Vault
        }
        s.rounding = sh.string("Sell_Rounding", s.rounding).trim().toUpperCase(Locale.ROOT);
        s.roundingDigits = Math.max(0, Math.min(4, sh.integer("Sell_Rounding_Digits", s.roundingDigits)));
        s.logSales = sh.bool("Log_Sales", s.logSales);
        s.testCommands = sh.bool("Test_Commands", false);
        s.baitSellRatio = Math.max(0, sh.num("Bait_Sell_Ratio", s.baitSellRatio));
        List<String> junk = sh.list("Junk_Types");
        s.junkTypes.addAll(junk.isEmpty() ? java.util.Collections.singletonList("杂项") : junk);
        Node afk = sh.node("Anti_Afk");
        s.antiAfk = afk.bool("Enable", s.antiAfk);
        s.afkMinMove = afk.num("Min_Move", s.afkMinMove);
        s.afkMinRotate = afk.num("Min_Rotate", s.afkMinRotate);
        s.afkMaxIdleCasts = Math.max(1, afk.integer("Max_Idle_Casts", s.afkMaxIdleCasts));
        s.afkPlaceholder = afk.string("Afk_Placeholder", s.afkPlaceholder);
        s.afkPlaceholderValue = afk.string("Afk_Value", s.afkPlaceholderValue);
        Node ui = sh.node("ShadowUI");
        s.shadowUiMenu = ui.bool("Menu", s.shadowUiMenu);
        s.shadowUiHud = ui.bool("Hud", s.shadowUiHud);
        s.panelTheme = ui.string("Theme", s.panelTheme);
        Node fight = sh.node("Fight");
        s.fightEntity = fight.bool("Show_Entity", s.fightEntity);
        s.fightTimeoutSeconds = Math.max(10, fight.integer("Timeout_Seconds", s.fightTimeoutSeconds));
        s.fightStartDistance = Math.max(3, fight.num("Start_Distance", s.fightStartDistance));
        s.importDreamFish = sh.bool("Import_DreamFish", s.importDreamFish);
        return s;
    }

    public boolean mysql() {
        return dbType.startsWith("MYSQL") || dbType.startsWith("MARIA");
    }

    /** 表名前缀：Server_Identifier 只留字母数字下划线，非空时加下划线。 */
    public String tablePrefix() {
        String id = serverId.replaceAll("[^A-Za-z0-9_]", "");
        return id.isEmpty() ? "shadowfish_" : id + "_shadowfish_";
    }

    @Override
    public String toString() {
        return "FishSettings{db=" + dbType + ", realistic=" + realistic + ", maxLevel=" + maxLevel + "}";
    }
}
