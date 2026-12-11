package me.clip.placeholderapi.expansion;

import me.clip.placeholderapi.PlaceholderHook;

/** 编译桩，没有实现。 */
public abstract class PlaceholderExpansion extends PlaceholderHook {
    public abstract String getIdentifier();

    public abstract String getAuthor();

    public abstract String getVersion();

    public boolean persist() {
        throw new UnsupportedOperationException("stub");
    }

    public boolean canRegister() {
        throw new UnsupportedOperationException("stub");
    }

    public boolean register() {
        throw new UnsupportedOperationException("stub");
    }
}
