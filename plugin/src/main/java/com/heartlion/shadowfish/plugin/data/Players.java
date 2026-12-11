package com.heartlion.shadowfish.plugin.data;

import com.heartlion.shadowfish.core.config.FishSettings;
import com.heartlion.shadowfish.core.storage.Database;
import com.heartlion.shadowfish.core.storage.FishStore;
import com.heartlion.shadowfish.core.storage.PlayerData;
import java.io.File;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * 玩家数据：登录前（异步线程）从数据库读好，在线期间放在内存里，定时、下线、关服时写回。
 * 数据库口令只传给 JDBC，不写进任何日志。
 */
public final class Players {
    private final Plugin plugin;
    private final Logger log;
    private final Map<UUID, PlayerData> online = new ConcurrentHashMap<UUID, PlayerData>();
    private final Map<UUID, PlayerData> preloaded = new ConcurrentHashMap<UUID, PlayerData>();
    /** 读数据库失败的玩家：这次在线期间用的是空数据，不写回去，免得盖掉真数据。 */
    private final java.util.Set<UUID> noSave = ConcurrentHashMap.newKeySet();
    private FishStore store;
    private Database db;
    private int saveTask = -1;

    public Players(Plugin plugin) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
    }

    /** 连数据库、建表。失败时返回 false（插件照样能用，但数据不存盘）。 */
    public boolean open(FishSettings s, File dataDir) {
        try {
            if (s.mysql()) {
                String url = "jdbc:mysql://" + s.dbHost + ":" + s.dbPort + "/" + s.dbName
                        + (s.dbParams == null || s.dbParams.isEmpty() ? "" : "?" + s.dbParams);
                db = new Database(url, s.dbUser, s.dbPassword, null, 4, 10);
                store = new FishStore(db, s.tablePrefix(), false);
            } else {
                File f = new File(dataDir, "Database/player.db");
                if (!f.getParentFile().exists() && !f.getParentFile().mkdirs()) {
                    log.warning("建不了文件夹 " + f.getParentFile());
                }
                db = new Database("jdbc:sqlite:" + f.getAbsolutePath(), null, null, null, 1, 10);
                store = new FishStore(db, s.tablePrefix(), true);
            }
            store.init();
            log.info("玩家数据：" + (s.mysql() ? "MySQL " + s.dbHost + ":" + s.dbPort + "/" + s.dbName : "SQLite")
                    + "，表前缀 " + s.tablePrefix());
        } catch (SQLException | RuntimeException e) {
            // 只写异常类型和数据库给的说明，不写连接参数
            log.severe("连不上数据库，钓鱼数据这次不会存盘：" + e.getClass().getSimpleName() + " " + e.getMessage());
            store = null;
            return false;
        }
        int period = Math.max(30, s.saveSeconds) * 20;
        saveTask = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, this::saveDirty, period, period)
                .getTaskId();
        return true;
    }

    public boolean ready() {
        return store != null;
    }

    /** AsyncPlayerPreLoginEvent 里调（异步线程）。 */
    public void preload(UUID id, String name) {
        noSave.remove(id);
        preloaded.put(id, read(id, name));
    }

    private PlayerData read(UUID id, String name) {
        if (store == null) {
            return new PlayerData(id, name);
        }
        try {
            return store.load(id, name);
        } catch (SQLException e) {
            log.log(Level.WARNING, "读不到 " + name + " 的钓鱼数据，这次先用空数据（不会覆盖数据库）", e);
            noSave.add(id);
            return new PlayerData(id, name);
        }
    }

    /** 玩家进服。preload 没跑到（比如 /reload）时在异步线程补读。 */
    public void join(final Player p) {
        PlayerData d = preloaded.remove(p.getUniqueId());
        if (d != null) {
            d.name = p.getName();
            online.put(p.getUniqueId(), d);
            return;
        }
        final UUID id = p.getUniqueId();
        final String name = p.getName();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            noSave.remove(id);
            online.putIfAbsent(id, read(id, name));
        });
    }

    /** 在线玩家的数据；还没读完返回 null。 */
    public PlayerData get(Player p) {
        return online.get(p.getUniqueId());
    }

    /** 离线玩家（管理指令用）：在线的直接给，不在线的从数据库读（会阻塞，调用方放到异步线程）。 */
    public PlayerData getOrLoad(OfflinePlayer p) {
        PlayerData d = online.get(p.getUniqueId());
        if (d != null) {
            return d;
        }
        return read(p.getUniqueId(), p.getName() == null ? p.getUniqueId().toString() : p.getName());
    }

    public void quit(Player p) {
        final PlayerData d = online.remove(p.getUniqueId());
        if (d == null) {
            return;
        }
        final PlayerData snap = d.snapshot();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> write(snap, d));
    }

    /** 离线玩家改完后存盘（在异步线程里调）。 */
    public void saveNow(PlayerData d) {
        write(d.snapshot(), d);
    }

    private void write(PlayerData snap, PlayerData live) {
        if (store == null || noSave.contains(snap.uuid)) {
            return;
        }
        try {
            store.save(snap);
        } catch (SQLException e) {
            live.markDirty();
            log.log(Level.WARNING, "存不了 " + snap.name + " 的钓鱼数据，下次定时存盘再试", e);
        }
    }

    private void saveDirty() {
        List<PlayerData> list = new ArrayList<PlayerData>(online.values());
        for (PlayerData d : list) {
            if (d.dirty()) {
                write(d.snapshot(), d);
            }
        }
    }

    /** 关服：同步存完所有人再关连接。 */
    public void close() {
        if (saveTask != -1) {
            Bukkit.getScheduler().cancelTask(saveTask);
            saveTask = -1;
        }
        for (PlayerData d : online.values()) {
            write(d.snapshot(), d);
        }
        online.clear();
        preloaded.clear();
        if (store != null) {
            store.close();
            store = null;
        }
    }
}
