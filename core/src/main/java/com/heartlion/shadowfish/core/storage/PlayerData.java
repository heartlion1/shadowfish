package com.heartlion.shadowfish.core.storage;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** 一个玩家的钓鱼数据（在主线程改，存盘时复制一份给异步线程）。 */
public final class PlayerData {
    /** 一个条目的钓获次数和首次钓到的时间（毫秒）。 */
    public static final class Catch {
        public int count;
        public long first;

        public Catch(int count, long first) {
            this.count = count;
            this.first = first;
        }
    }

    public final UUID uuid;
    public String name;
    public int level = 1;
    public double exp;
    public long totalCaught;
    /** 挂在钩上的饵（null = 没挂）。 */
    public String hookedBait;
    /** 上次挂的饵，自动挂饵时优先找它。 */
    public String lastBait;
    public final Map<String, Catch> catches = new LinkedHashMap<String, Catch>();
    private boolean dirty;

    public PlayerData(UUID uuid, String name) {
        this.uuid = uuid;
        this.name = name;
    }

    public synchronized void markDirty() {
        dirty = true;
    }

    public synchronized boolean dirty() {
        return dirty;
    }

    /** 取一份快照并清掉 dirty（存盘失败时调 markDirty 重来）。 */
    public synchronized PlayerData snapshot() {
        PlayerData c = new PlayerData(uuid, name);
        c.level = level;
        c.exp = exp;
        c.totalCaught = totalCaught;
        c.hookedBait = hookedBait;
        c.lastBait = lastBait;
        for (Map.Entry<String, Catch> e : catches.entrySet()) {
            c.catches.put(e.getKey(), new Catch(e.getValue().count, e.getValue().first));
        }
        dirty = false;
        return c;
    }

    /** 记一次钓获，返回是不是第一次钓到这个条目。 */
    public synchronized boolean recordCatch(String entryId, long now) {
        totalCaught++;
        Catch c = catches.get(entryId);
        boolean first = c == null || c.count <= 0;
        if (c == null) {
            catches.put(entryId, new Catch(1, now));
        } else {
            if (c.count <= 0) {
                c.first = now;
            }
            c.count++;
        }
        dirty = true;
        return first;
    }

    public synchronized int count(String entryId) {
        Catch c = catches.get(entryId);
        return c == null ? 0 : c.count;
    }
}
