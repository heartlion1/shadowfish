package com.heartlion.shadowfish.plugin.menu;

import java.util.Locale;

/** 菜单的 7 页（config 里 Menu.Enable_&lt;键&gt; / Permission_&lt;键&gt;）。 */
public enum Page {
    MAIN("Main"),
    PLAYER("Player"),
    CAREER("Career"),
    GUIDE("Guide"),
    BUY_BAIT("Buy_Bait"),
    SELL_BAIT("Sell_Bait"),
    SELL_FISH("Sell_Fish");

    public final String key;

    Page(String key) {
        this.key = key;
    }

    public String titleKey() {
        return "Menu.Title_" + key;
    }

    public String tabKey() {
        return this == MAIN ? "Menu.Title_Main" : "Menu.Main_" + key;
    }

    /** 指令里的页名：main / player / career / guide / buy / sellbait / sellfish（也认 config 键名）。 */
    public static Page parse(String s) {
        if (s == null) {
            return MAIN;
        }
        String k = s.toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
        switch (k) {
            case "player":
            case "stats":
                return PLAYER;
            case "career":
            case "dex":
            case "collection":
                return CAREER;
            case "guide":
            case "help":
                return GUIDE;
            case "buy":
            case "buybait":
                return BUY_BAIT;
            case "sellbait":
                return SELL_BAIT;
            case "sell":
            case "sellfish":
                return SELL_FISH;
            default:
                return MAIN;
        }
    }
}
