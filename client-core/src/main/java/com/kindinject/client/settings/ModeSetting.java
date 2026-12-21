package com.kindinject.client.settings;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** One value out of a fixed list. Shown as a mode selector (segments) or a dropdown. */
public final class ModeSetting extends Setting<String> {
    public enum Style { SELECTOR, DROPDOWN }

    private final List<String> modes;
    private Style style = Style.SELECTOR;

    public ModeSetting(String name, String value, String... modes) {
        super(name, value);
        this.modes = Collections.unmodifiableList(Arrays.asList(modes));
        if (!this.modes.contains(value)) throw new IllegalArgumentException("Unknown mode " + value);
    }

    public ModeSetting dropdown() { style = Style.DROPDOWN; return this; }
    public Style style() { return style; }
    public List<String> modes() { return modes; }
    public int index() { return modes.indexOf(value); }

    public void cycle() { set(modes.get((index() + 1) % modes.size())); }

    @Override
    public void set(String v) {
        if (!modes.contains(v)) throw new IllegalArgumentException("Unknown mode " + v);
        super.set(v);
    }

    public String serialize() { return value; }

    public boolean deserialize(String text) {
        if (!modes.contains(text)) return false;
        set(text);
        return true;
    }
}
