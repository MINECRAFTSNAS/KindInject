package com.kindinject.client.settings;

public final class BooleanSetting extends Setting<Boolean> {
    public BooleanSetting(String name, boolean value) { super(name, value); }
    public void toggle() { value = !value; }
    public String serialize() { return String.valueOf(value); }
    public boolean deserialize(String text) {
        if ("true".equalsIgnoreCase(text)) { value = true; return true; }
        if ("false".equalsIgnoreCase(text)) { value = false; return true; }
        return false;
    }
}
