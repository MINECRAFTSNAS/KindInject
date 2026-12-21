package com.kindinject.client.settings;

import com.kindinject.client.input.Keys;

/** A key, stored as a portable (GLFW numbered) key code; -1 means unbound. */
public final class KeybindSetting extends Setting<Integer> {
    public KeybindSetting(String name, int key) { super(name, key); }

    @Override
    public void set(Integer v) { super.set(v == null || v < 0 ? Keys.NONE : v); }

    public String keyName() { return Keys.name(value); }

    public String serialize() { return Keys.name(value); }

    public boolean deserialize(String text) {
        int k = Keys.parse(text);
        if (k == Keys.NONE && !"NONE".equalsIgnoreCase(text == null ? "" : text.trim())) return false;
        set(k);
        return true;
    }
}
