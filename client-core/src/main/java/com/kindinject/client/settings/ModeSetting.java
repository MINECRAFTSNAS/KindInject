package com.kindinject.client.settings;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class ModeSetting extends Setting<String> {
    private final List<String> modes;

    public ModeSetting(String name, String value, String... modes) {
        super(name, value);
        this.modes = Collections.unmodifiableList(Arrays.asList(modes));
        if (!this.modes.contains(value)) throw new IllegalArgumentException("Unknown mode " + value);
    }

    public List<String> modes() { return modes; }

    public void cycle() {
        int i = modes.indexOf(value);
        value = modes.get((i + 1) % modes.size());
    }

    public String serialize() { return value; }

    public boolean deserialize(String text) {
        if (!modes.contains(text)) return false;
        value = text;
        return true;
    }
}
