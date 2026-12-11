package com.heartlion.shadowfish.plugin.hook;

import java.lang.reflect.Method;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;

/**
 * 通过 Vault 调经济插件（反射，编译和运行都不需要 Vault 的 jar）。GemsEconomy 之类注册到 Vault 后也能用。
 * 用 Vault 1.4 以后就有的 OfflinePlayer 版本方法。
 */
public final class VaultBridge {
    private static final String API = "net.milkbowl.vault.economy.Economy";
    private final Logger log;
    private Object provider;
    private Method has;
    private Method withdraw;
    private Method deposit;
    private Method balance;
    private Method success;
    private long lastTry;

    public VaultBridge(Logger log) {
        this.log = log;
    }

    private synchronized boolean hook() {
        if (provider != null) {
            return true;
        }
        long now = System.currentTimeMillis();
        if (now - lastTry < 5000) {
            return false;
        }
        lastTry = now;
        Plugin vault = Bukkit.getPluginManager().getPlugin("Vault");
        if (vault == null || !vault.isEnabled()) {
            return false;
        }
        try {
            Class<?> api = Class.forName(API, true, vault.getClass().getClassLoader());
            RegisteredServiceProvider<?> rsp = registration(api);
            if (rsp == null || rsp.getProvider() == null) {
                return false;
            }
            has = api.getMethod("has", OfflinePlayer.class, double.class);
            withdraw = api.getMethod("withdrawPlayer", OfflinePlayer.class, double.class);
            deposit = api.getMethod("depositPlayer", OfflinePlayer.class, double.class);
            balance = api.getMethod("getBalance", OfflinePlayer.class);
            success = withdraw.getReturnType().getMethod("transactionSuccess");
            provider = rsp.getProvider();
            log.info("经济：已对接 Vault（" + api.getMethod("getName").invoke(provider) + "）");
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            log.log(Level.WARNING, "对接 Vault 经济失败", e);
            return false;
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static RegisteredServiceProvider<?> registration(Class<?> api) {
        return Bukkit.getServicesManager().getRegistration((Class) api);
    }

    public boolean ready() {
        return hook();
    }

    public boolean has(OfflinePlayer p, double amount) {
        if (amount <= 0) {
            return true;
        }
        if (!hook()) {
            return false;
        }
        try {
            return (Boolean) has.invoke(provider, p, amount);
        } catch (ReflectiveOperationException | RuntimeException e) {
            log.log(Level.WARNING, "查询余额失败", e);
            return false;
        }
    }

    public boolean withdraw(OfflinePlayer p, double amount) {
        return change(withdraw, p, amount);
    }

    public boolean deposit(OfflinePlayer p, double amount) {
        return change(deposit, p, amount);
    }

    private boolean change(Method m, OfflinePlayer p, double amount) {
        if (amount <= 0) {
            return true;
        }
        if (!hook()) {
            return false;
        }
        try {
            Object r = m.invoke(provider, p, amount);
            return r != null && (Boolean) success.invoke(r);
        } catch (ReflectiveOperationException | RuntimeException e) {
            log.log(Level.WARNING, "经济操作失败：" + m.getName() + " " + p.getName() + " " + amount, e);
            return false;
        }
    }

    public double balance(OfflinePlayer p) {
        if (!hook()) {
            return -1;
        }
        try {
            return (Double) balance.invoke(provider, p);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return -1;
        }
    }
}
