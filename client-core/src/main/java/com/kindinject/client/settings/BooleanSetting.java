package com.kindinject.client.settings;

public final class BooleanSetting extends Setting<Boolean> {
    public BooleanSetting(String name, boolean value) { super(name, value); }
    public void toggle() { set(!value); }
    public String serialize() { return String.valueOf(value); }
    public boolean deserialize(String text) {
        if ("true".equalsIgnoreCase(text)) { set(true); return true; }
        if ("false".equalsIgnoreCase(text)) { set(false); return true; }
        return false;
    }
}
