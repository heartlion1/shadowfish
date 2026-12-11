package com.heartlion.shadowfish.core.storage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.UUID;

/**
 * 玩家数据表（SQLite 或 MySQL，表名带 Server_Identifier 前缀）：
 * <pre>
 *   &lt;前缀&gt;players (uuid, name, level, exp, total, hooked_bait, last_bait, updated)
 *   &lt;前缀&gt;catches (uuid, entry, cnt, first_time)
 * </pre>
 * 写入用「先 UPDATE，0 行再 INSERT」，网易 1.12.2 自带的老 sqlite-jdbc 也能用。所有方法都在异步线程调用。
 * 不记录连接信息，异常信息里也不带口令（JDBC 驱动的异常本身不含口令）。
 */
public final class FishStore implements AutoCloseable {
    private final Database db;
    private final String players;
    private final String catches;
    private final boolean sqlite;

    public FishStore(Database db, String tablePrefix, boolean sqlite) {
        this.db = db;
        String p = tablePrefix.replaceAll("[^A-Za-z0-9_]", "");
        this.players = p + "players";
        this.catches = p + "catches";
        this.sqlite = sqlite;
    }

    public void init() throws SQLException {
        try (Database.Lease l = db.lease(10); Statement st = l.connection().createStatement()) {
            String text = sqlite ? "TEXT" : "VARCHAR(64)";
            st.executeUpdate("CREATE TABLE IF NOT EXISTS " + players + " ("
                    + "uuid VARCHAR(36) NOT NULL PRIMARY KEY, name VARCHAR(32), level INT NOT NULL DEFAULT 1, "
                    + "exp DOUBLE NOT NULL DEFAULT 0, total BIGINT NOT NULL DEFAULT 0, hooked_bait " + text + ", "
                    + "last_bait " + text + ", updated BIGINT NOT NULL DEFAULT 0)"
                    + (sqlite ? "" : " DEFAULT CHARSET=utf8mb4"));
            st.executeUpdate("CREATE TABLE IF NOT EXISTS " + catches + " ("
                    + "uuid VARCHAR(36) NOT NULL, entry VARCHAR(64) NOT NULL, cnt INT NOT NULL DEFAULT 0, "
                    + "first_time BIGINT NOT NULL DEFAULT 0, PRIMARY KEY (uuid, entry))"
                    + (sqlite ? "" : " DEFAULT CHARSET=utf8mb4"));
        }
    }

    public PlayerData load(UUID uuid, String name) throws SQLException {
        PlayerData d = new PlayerData(uuid, name);
        try (Database.Lease l = db.lease(10)) {
            Connection c = l.connection();
            try (PreparedStatement ps = c.prepareStatement("SELECT level, exp, total, hooked_bait, last_bait FROM "
                    + players + " WHERE uuid = ?")) {
                ps.setString(1, uuid.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        d.level = Math.max(1, rs.getInt(1));
                        d.exp = rs.getDouble(2);
                        d.totalCaught = rs.getLong(3);
                        d.hookedBait = rs.getString(4);
                        d.lastBait = rs.getString(5);
                    }
                }
            }
            try (PreparedStatement ps = c.prepareStatement("SELECT entry, cnt, first_time FROM " + catches
                    + " WHERE uuid = ?")) {
                ps.setString(1, uuid.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        d.catches.put(rs.getString(1), new PlayerData.Catch(rs.getInt(2), rs.getLong(3)));
                    }
                }
            }
        } catch (SQLException e) {
            throw e;
        }
        return d;
    }

    /** 存一份快照（整份写：玩家一行 + 每个条目一行）。 */
    public void save(PlayerData d) throws SQLException {
        try (Database.Lease l = db.lease(10)) {
            Connection c = l.connection();
            c.setAutoCommit(false);
            try {
                try (PreparedStatement up = c.prepareStatement("UPDATE " + players
                        + " SET name = ?, level = ?, exp = ?, total = ?, hooked_bait = ?, last_bait = ?, updated = ? WHERE uuid = ?")) {
                    up.setString(1, d.name);
                    up.setInt(2, d.level);
                    up.setDouble(3, d.exp);
                    up.setLong(4, d.totalCaught);
                    up.setString(5, d.hookedBait);
                    up.setString(6, d.lastBait);
                    up.setLong(7, System.currentTimeMillis());
                    up.setString(8, d.uuid.toString());
                    if (up.executeUpdate() == 0) {
                        try (PreparedStatement ins = c.prepareStatement("INSERT INTO " + players
                                + " (uuid, name, level, exp, total, hooked_bait, last_bait, updated) VALUES (?,?,?,?,?,?,?,?)")) {
                            ins.setString(1, d.uuid.toString());
                            ins.setString(2, d.name);
                            ins.setInt(3, d.level);
                            ins.setDouble(4, d.exp);
                            ins.setLong(5, d.totalCaught);
                            ins.setString(6, d.hookedBait);
                            ins.setString(7, d.lastBait);
                            ins.setLong(8, System.currentTimeMillis());
                            ins.executeUpdate();
                        }
                    }
                }
                try (PreparedStatement up = c.prepareStatement("UPDATE " + catches
                        + " SET cnt = ?, first_time = ? WHERE uuid = ? AND entry = ?");
                     PreparedStatement ins = c.prepareStatement("INSERT INTO " + catches
                             + " (uuid, entry, cnt, first_time) VALUES (?,?,?,?)")) {
                    for (Map.Entry<String, PlayerData.Catch> e : d.catches.entrySet()) {
                        up.setInt(1, e.getValue().count);
                        up.setLong(2, e.getValue().first);
                        up.setString(3, d.uuid.toString());
                        up.setString(4, e.getKey());
                        if (up.executeUpdate() == 0) {
                            ins.setString(1, d.uuid.toString());
                            ins.setString(2, e.getKey());
                            ins.setInt(3, e.getValue().count);
                            ins.setLong(4, e.getValue().first);
                            ins.executeUpdate();
                        }
                    }
                }
                c.commit();
            } catch (SQLException e) {
                l.markBroken();
                throw e;
            }
        }
    }

    /** 管理员清空某个玩家某条目的记录（测试用，cnt 归零）。 */
    public void delete(UUID uuid) throws SQLException {
        try (Database.Lease l = db.lease(10)) {
            for (String t : new String[]{players, catches}) {
                try (PreparedStatement ps = l.connection().prepareStatement("DELETE FROM " + t + " WHERE uuid = ?")) {
                    ps.setString(1, uuid.toString());
                    ps.executeUpdate();
                }
            }
        }
    }

    @Override
    public void close() {
        db.close();
    }
}
