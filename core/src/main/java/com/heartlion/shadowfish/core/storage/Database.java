package com.heartlion.shadowfish.core.storage;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * 很小的 JDBC 连接池：最多 size 个连接，用前检查连接还活着。
 * 钓鱼数据的写操作不多，不值得为它打包 HikariCP（还得改包名避免和其他插件冲突）。SQLite 时 size 用 1，所有读写排队，不会互相锁库。
 */
public final class Database implements AutoCloseable {

    /** 一次借出的连接，用完 close 归还。 */
    public final class Lease implements AutoCloseable {
        private final Connection connection;
        private boolean broken;

        Lease(Connection connection) {
            this.connection = connection;
        }

        public Connection connection() {
            return connection;
        }

        /** 出过 SQL 错误的连接不放回池里。 */
        public void markBroken() {
            broken = true;
        }

        @Override
        public void close() {
            giveBack(connection, broken);
        }
    }

    private final String url;
    private final String user;
    private final String password;
    private final int size;
    private final int queryTimeoutSeconds;
    private final BlockingQueue<Connection> idle;
    private final Object lock = new Object();
    private int open;
    private volatile boolean closed;

    public Database(String url, String user, String password, String driverClass, int size,
                    int queryTimeoutSeconds) {
        this.url = url;
        this.user = user;
        this.password = password;
        this.size = size;
        this.queryTimeoutSeconds = queryTimeoutSeconds;
        this.idle = new ArrayBlockingQueue<Connection>(size);
        loadDriver(driverClass, url);
    }

    private static void loadDriver(String driverClass, String url) {
        List<String> candidates = new ArrayList<String>();
        if (driverClass != null && !driverClass.isEmpty()) {
            candidates.add(driverClass);
        } else if (url.startsWith("jdbc:mysql:")) {
            // Spigot 1.12.2 自带 com.mysql.jdbc.Driver（5.1）；新服务器可能带的是 8.x
            candidates.add("com.mysql.cj.jdbc.Driver");
            candidates.add("com.mysql.jdbc.Driver");
        } else if (url.startsWith("jdbc:mariadb:")) {
            candidates.add("org.mariadb.jdbc.Driver");
        } else if (url.startsWith("jdbc:sqlite:")) {
            // 1.12.2 和 1.21.11 的 Spigot/Paper 都自带 sqlite-jdbc
            candidates.add("org.sqlite.JDBC");
        }
        for (String c : candidates) {
            try {
                Class.forName(c);
                return;
            } catch (ClassNotFoundException ignored) {
                // 试下一个
            }
        }
        // 都没找到时交给 DriverManager 自己找（JDBC 4 自动注册）
    }

    public int queryTimeoutSeconds() {
        return queryTimeoutSeconds;
    }

    /** 借一个连接，最多等 waitSeconds 秒。 */
    public Lease lease(int waitSeconds) throws SQLException {
        if (closed) {
            throw new SQLException("数据库连接池已关闭");
        }
        Connection c = idle.poll();
        while (c != null) {
            if (valid(c)) {
                return new Lease(c);
            }
            discard(c);
            c = idle.poll();
        }
        synchronized (lock) {
            if (open < size) {
                open++;
                try {
                    return new Lease(DriverManager.getConnection(url, user, password));
                } catch (SQLException e) {
                    open--;
                    throw e;
                }
            }
        }
        try {
            c = idle.poll(waitSeconds, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SQLException("等待数据库连接时被中断", e);
        }
        if (c == null) {
            throw new SQLException("等了 " + waitSeconds + " 秒没有空闲的数据库连接");
        }
        if (!valid(c)) {
            discard(c);
            return lease(waitSeconds);
        }
        return new Lease(c);
    }

    private static boolean valid(Connection c) {
        try {
            return !c.isClosed() && c.isValid(2);
        } catch (SQLException e) {
            return false;
        }
    }

    private void giveBack(Connection c, boolean broken) {
        try {
            if (!c.getAutoCommit()) {
                c.rollback();
                c.setAutoCommit(true);
            }
        } catch (SQLException e) {
            broken = true;
        }
        if (broken || closed || !idle.offer(c)) {
            discard(c);
        }
    }

    private void discard(Connection c) {
        synchronized (lock) {
            open--;
        }
        try {
            c.close();
        } catch (SQLException ignored) {
            // 已经坏了
        }
    }

    @Override
    public void close() {
        closed = true;
        Connection c;
        while ((c = idle.poll()) != null) {
            discard(c);
        }
    }
}
