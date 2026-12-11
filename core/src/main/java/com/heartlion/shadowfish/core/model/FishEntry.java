package com.heartlion.shadowfish.core.model;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/** fish.yml 的一个条目（鱼或杂物）。 */
public final class FishEntry {
    public final String id;
    public final String name;
    public final String material;
    public final short data;
    /** 类型文字，没写时为空串。 */
    public final String type;
    public final double averageLength;
    public final double averageWeight;
    public final double price;
    public final double exp;
    public final double power;
    public final double maxPower;
    /** 饵 id → 权重/成功率，按文件里的顺序。 */
    public final Map<String, BaitChance> baits;
    public final Requirement requirement;
    public final boolean asBait;
    public final boolean buyable;
    public final double baitPrice;
    public final boolean shiny;
    public final boolean unbreakable;
    public final List<String> flags;
    public final List<String> lores;
    public final List<String> messages;
    public final List<String> commands;
    /** 杂物（Type 写 杂项，或材料不是生鱼）。图鉴的「鱼种数」只算鱼。 */
    public final boolean junk;
    public final int order;

    public FishEntry(String id, String name, String material, short data, String type, double averageLength,
                     double averageWeight, double price, double exp, double power, double maxPower,
                     Map<String, BaitChance> baits, Requirement requirement, boolean asBait, boolean buyable,
                     double baitPrice, boolean shiny, boolean unbreakable, List<String> flags, List<String> lores,
                     List<String> messages, List<String> commands, boolean junk, int order) {
        this.id = id;
        this.name = name;
        this.material = material;
        this.data = data;
        this.type = type;
        this.averageLength = averageLength;
        this.averageWeight = averageWeight;
        this.price = price;
        this.exp = exp;
        this.power = power;
        this.maxPower = maxPower;
        this.baits = Collections.unmodifiableMap(baits);
        this.requirement = requirement;
        this.asBait = asBait;
        this.buyable = buyable;
        this.baitPrice = baitPrice;
        this.shiny = shiny;
        this.unbreakable = unbreakable;
        this.flags = Collections.unmodifiableList(flags);
        this.lores = Collections.unmodifiableList(lores);
        this.messages = Collections.unmodifiableList(messages);
        this.commands = Collections.unmodifiableList(commands);
        this.junk = junk;
        this.order = order;
    }

    public BaitChance chance(String baitId) {
        return baitId == null ? null : baits.get(baitId);
    }
}
