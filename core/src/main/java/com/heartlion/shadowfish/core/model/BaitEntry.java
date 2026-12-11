package com.heartlion.shadowfish.core.model;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/** bait.yml 的一种鱼饵，或者 fish.yml 里 As_Bait 的活饵（live = true，物品就是那条鱼）。 */
public final class BaitEntry {
    public final String id;
    public final String name;
    public final String material;
    public final short data;
    public final boolean shiny;
    public final boolean unbreakable;
    public final boolean buyable;
    public final double price;
    public final Requirement requirement;
    /** 附魔名 → 等级。 */
    public final Map<String, Integer> enchantments;
    public final List<String> flags;
    public final List<String> lores;
    public final boolean live;
    public final int order;

    public BaitEntry(String id, String name, String material, short data, boolean shiny, boolean unbreakable,
                     boolean buyable, double price, Requirement requirement, Map<String, Integer> enchantments,
                     List<String> flags, List<String> lores, boolean live, int order) {
        this.id = id;
        this.name = name;
        this.material = material;
        this.data = data;
        this.shiny = shiny;
        this.unbreakable = unbreakable;
        this.buyable = buyable;
        this.price = price;
        this.requirement = requirement;
        this.enchantments = Collections.unmodifiableMap(enchantments);
        this.flags = Collections.unmodifiableList(flags);
        this.lores = Collections.unmodifiableList(lores);
        this.live = live;
        this.order = order;
    }
}
