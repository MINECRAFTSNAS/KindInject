package com.kindinject.client.settings;

public abstract class Setting<T> {
    private final String name;
    protected T value;

    protected Setting(String name, T value) {
        this.name = name;
        this.value = value;
    }

    public String name() { return name; }
    public T get() { return value; }
    public void set(T value) { this.value = value; }

    /** Serialized form for config files. */
    public abstract String serialize();

    /** @return false when the text could not be parsed (value unchanged) */
    public abstract boolean deserialize(String text);
}
