package com.heartlion.shadowfish.plugin.panel;

import com.google.gson.JsonObject;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;

/**
 * 把 Bukkit 物品转成 ShadowUI slot 组件的 item 字段（id、count、meta、nbt）。
 * 1.12.2 的 Bukkit API 拿不到物品的注册名和 NBT，这里用反射调服务端的 CraftItemStack.asNMSCopy 再 save，
 * 得到 {id:"minecraft:xxx",Count:..,Damage:..,tag:{...}}；名字、说明（含价格信息）和附魔光效都在 tag 里。
 * 反射失败时退回到 "minecraft:" + 材料名，不带 NBT。
 */
public final class ItemJson {
    private static Method asNmsCopy;
    private static Method save;
    private static Class<?> tagClass;
    private static Method getString;
    private static Method getShort;
    private static Method hasKey;
    private static Method get;
    private static boolean tried;
    private static boolean broken;

    private ItemJson() {
    }

    public static JsonObject item(String id, int count, int meta, String nbt) {
        JsonObject o = new JsonObject();
        o.addProperty("id", id);
        o.addProperty("count", count);
        o.addProperty("meta", meta);
        if (nbt != null && !nbt.isEmpty()) {
            o.addProperty("nbt", nbt);
        }
        return o;
    }

    @SuppressWarnings("deprecation")
    public static JsonObject of(ItemStack stack, Logger log) {
        if (stack == null) {
            return item("minecraft:barrier", 1, 0, null);
        }
        JsonObject viaNms = nms(stack, log);
        if (viaNms != null) {
            return viaNms;
        }
        return item("minecraft:" + stack.getType().name().toLowerCase(Locale.ROOT), stack.getAmount(),
                stack.getDurability(), null);
    }

    private static synchronized boolean init(Logger log) {
        if (tried) {
            return !broken;
        }
        tried = true;
        try {
            String craft = Bukkit.getServer().getClass().getPackage().getName();
            Class<?> craftStack = Class.forName(craft + ".inventory.CraftItemStack");
            asNmsCopy = craftStack.getMethod("asNMSCopy", ItemStack.class);
            Class<?> nmsStack = asNmsCopy.getReturnType();
            tagClass = Class.forName(nmsStack.getPackage().getName() + ".NBTTagCompound");
            save = nmsStack.getMethod("save", tagClass);
            getString = tagClass.getMethod("getString", String.class);
            getShort = tagClass.getMethod("getShort", String.class);
            hasKey = tagClass.getMethod("hasKey", String.class);
            get = tagClass.getMethod("get", String.class);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            broken = true;
            log.log(Level.WARNING, "读不到物品的注册名和 NBT，面板上的物品只显示材料（名字、说明、光效可能不对）", e);
        }
        return !broken;
    }

    private static JsonObject nms(ItemStack stack, Logger log) {
        if (!init(log)) {
            return null;
        }
        try {
            Object copy = asNmsCopy.invoke(null, stack);
            Object tag = save.invoke(copy, tagClass.getConstructor().newInstance());
            String id = (String) getString.invoke(tag, "id");
            if (id == null || id.isEmpty()) {
                return null;
            }
            int meta = (Short) getShort.invoke(tag, "Damage");
            String nbt = null;
            if ((Boolean) hasKey.invoke(tag, "tag")) {
                nbt = String.valueOf(get.invoke(tag, "tag"));
            }
            return item(id, stack.getAmount(), meta, nbt);
        } catch (ReflectiveOperationException | RuntimeException e) {
            log.log(Level.FINE, "物品转 JSON 失败：" + stack, e);
            return null;
        }
    }
}
