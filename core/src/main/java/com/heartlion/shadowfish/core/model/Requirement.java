package com.heartlion.shadowfish.core.model;

/** 等级门槛和权限门槛（0 / null 表示不限）。 */
public final class Requirement {
    public static final Requirement NONE = new Requirement(0, null);
    public final int level;
    public final String permission;

    public Requirement(int level, String permission) {
        this.level = level;
        this.permission = permission;
    }

    public boolean levelOk(int playerLevel) {
        return playerLevel >= level;
    }
}
