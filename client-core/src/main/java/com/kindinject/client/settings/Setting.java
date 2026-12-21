package com.kindinject.client.settings;

import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A typed, observable module setting. The GUI edits settings only through {@link #set}, so every
 * change reaches the module's listeners and is picked up by the ConfigManager.
 */
public abstract class Setting<T> {

    public interface ChangeListener { void changed(Setting<?> setting); }

    private final String name;
    private final T defaultValue;
    private String description = "";
    protected T value;
    private final CopyOnWriteArrayList<ChangeListener> listeners = new CopyOnWriteArrayList<ChangeListener>();

    protected Setting(String name, T value) {
        this.name = name;
        this.value = value;
        this.defaultValue = value;
    }

    public String name() { return name; }
    public T get() { return value; }
    public T defaultValue() { return defaultValue; }
    public String description() { return description; }

    @SuppressWarnings("unchecked")
    public <S extends Setting<T>> S describe(String text) { this.description = text == null ? "" : text; return (S) this; }

    public void set(T v) {
        T old = value;
        value = v;
        if (old == null ? v != null : !old.equals(v)) fire();
    }

    /** Restores the value the setting was created with. */
    public void reset() { set(defaultValue); }

    public void addListener(ChangeListener l) { listeners.add(l); }

    protected final void fire() {
        for (ChangeListener l : listeners) {
            try { l.changed(this); } catch (Throwable ignored) { /* a listener never breaks the GUI */ }
        }
    }

    /** Serialized form for config files. */
    public abstract String serialize();

    /** @return false when the text could not be parsed (value unchanged) */
    public abstract boolean deserialize(String text);
}
