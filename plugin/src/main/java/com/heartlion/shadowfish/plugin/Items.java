package com.heartlion.shadowfish.plugin;

import com.heartlion.shadowfish.core.logic.Sizes;
import com.heartlion.shadowfish.core.model.BaitEntry;
import com.heartlion.shadowfish.core.model.FishEntry;
import com.heartlion.shadowfish.core.text.Marker;
import com.heartlion.shadowfish.core.text.Template;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * 做鱼和饵的物品，以及认出背包里的鱼和饵。
 * <p>
 * 物品名就是配置里的 Name（转了色码），一个字都不加，ShadowModelPlugin 按「材料 + 数据值 + 名字」匹配图标时能对上。
 * 认物品靠 lore 最后一行末尾的隐形标记（全是 § 色码，看不见）；DreamFish 时代钓的鱼没有标记，就按「材料 + 名字」认。
 */
public final class Items {
    private Items() {
    }

    @SuppressWarnings("deprecation")
    private static ItemStack base(String material, short data, int amount) {
        Material m = Registry.material(material);
        return new ItemStack(m, Math.max(1, amount), data);
    }

    private static void decorate(ItemMeta meta, boolean shiny, boolean unbreakable, List<String> flags,
                                 Map<String, Integer> enchants) {
        if (enchants != null) {
            for (Map.Entry<String, Integer> e : enchants.entrySet()) {
                Enchantment en = Enchantment.getByName(e.getKey().toUpperCase(Locale.ROOT));
                if (en != null) {
                    meta.addEnchant(en, Math.max(1, e.getValue()), true);
                }
            }
        }
        if (shiny && !meta.hasEnchants()) {
            meta.addEnchant(Enchantment.DURABILITY, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        if (unbreakable) {
            meta.setUnbreakable(true);
        }
        if (flags != null) {
            for (String f : flags) {
                try {
                    meta.addItemFlags(ItemFlag.valueOf(f.trim().toUpperCase(Locale.ROOT)));
                } catch (IllegalArgumentException ignored) {
                    // 1.12.2 没有这个标记，忽略
                }
            }
        }
    }

    private static void mark(List<String> lore, char kind, String id) {
        String m = Marker.encode(kind, id);
        if (lore.isEmpty()) {
            lore.add(m);
        } else {
            int last = lore.size() - 1;
            lore.set(last, lore.get(last) + m);
        }
    }

    /** 钓上来的鱼（length/weight ≤ 0 表示不写体长体重，比如杂物或商店里的活饵）。 */
    public static ItemStack fish(FishEntry f, double length, double weight, int amount, Lang lang, String currency) {
        ItemStack it = base(f.material, f.data, amount);
        ItemMeta meta = it.getItemMeta();
        meta.setDisplayName(Template.color(f.name));
        List<String> lore = new ArrayList<String>();
        for (String l : f.lores) {
            lore.add(Template.color(l));
        }
        if (!f.junk && !Template.strip(f.type == null ? "" : f.type).isEmpty()) {
            lore.add(lang.get("Item.Type", "type", Template.color(f.type)));
        }
        if (length > 0) {
            lore.add(lang.get("Item.Length", "length", Sizes.money(Sizes.round(length, 1))));
        }
        if (weight > 0) {
            lore.add(lang.get("Item.Weight", "weight", Sizes.money(Sizes.round(weight, 2))));
        }
        if (f.price > 0) {
            lore.add(lang.get("Item.Price", "price", Sizes.money(f.price), "currency", currency));
        }
        mark(lore, 'F', f.id);
        meta.setLore(lore);
        decorate(meta, f.shiny, f.unbreakable, f.flags, null);
        it.setItemMeta(meta);
        return it;
    }

    public static ItemStack bait(BaitEntry b, int amount, Lang lang, String currency, boolean showPrice) {
        ItemStack it = base(b.material, b.data, amount);
        ItemMeta meta = it.getItemMeta();
        meta.setDisplayName(Template.color(b.name));
        List<String> lore = new ArrayList<String>();
        for (String l : b.lores) {
            lore.add(Template.color(l));
        }
        if (b.requirement.level > 1) {
            lore.add(lang.get("Item.Bait_Level", "level", b.requirement.level));
        }
        if (showPrice && b.price > 0) {
            lore.add(lang.get("Item.Bait_Price", "price", Sizes.money(b.price), "currency", currency));
        }
        mark(lore, 'B', b.id);
        meta.setLore(lore);
        decorate(meta, b.shiny, b.unbreakable, b.flags, b.enchantments);
        it.setItemMeta(meta);
        return it;
    }

    /** 物品上的标记：{种类, id}；没有标记返回 null。 */
    public static String[] marker(ItemStack it) {
        if (it == null || it.getType() == Material.AIR || !it.hasItemMeta()) {
            return null;
        }
        ItemMeta meta = it.getItemMeta();
        if (!meta.hasLore()) {
            return null;
        }
        List<String> lore = meta.getLore();
        for (int i = lore.size() - 1; i >= 0; i--) {
            String[] d = Marker.decode(lore.get(i));
            if (d != null) {
                return d;
            }
        }
        return null;
    }

    private static boolean nameMatches(ItemStack it, String material, String name) {
        if (it == null || !it.hasItemMeta() || !it.getItemMeta().hasDisplayName()) {
            return false;
        }
        return it.getType() == Registry.material(material)
                && it.getItemMeta().getDisplayName().equals(Template.color(name));
    }

    /** 这件物品是哪条鱼（没有标记时按材料 + 名字认）。 */
    public static FishEntry fishOf(ItemStack it, Registry reg) {
        String[] m = marker(it);
        if (m != null) {
            return "F".equals(m[0]) ? reg.fish.get(m[1]) : null;
        }
        if (it == null || !it.hasItemMeta()) {
            return null;
        }
        for (FishEntry f : reg.fish.values()) {
            if (nameMatches(it, f.material, f.name)) {
                return f;
            }
        }
        return null;
    }

    /** 这件物品是哪种饵（活饵是 As_Bait 的鱼，id 相同）。 */
    public static BaitEntry baitOf(ItemStack it, Registry reg) {
        String[] m = marker(it);
        if (m != null) {
            return reg.baits.get(m[1]);
        }
        if (it == null || !it.hasItemMeta()) {
            return null;
        }
        for (BaitEntry b : reg.baits.values()) {
            if (nameMatches(it, b.material, b.name)) {
                return b;
            }
        }
        return null;
    }
}
