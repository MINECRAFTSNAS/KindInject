package com.kindinject.common;

/** Minecraft versions this project supports. */
public enum GameVersion {
    V1_8_9("1.8.9", 8),
    V1_21_11("1.21.11", 21),
    UNKNOWN("unknown", 0);

    private final String id;
    private final int javaMajor;

    GameVersion(String id, int javaMajor) {
        this.id = id;
        this.javaMajor = javaMajor;
    }

    public String id() { return id; }

    /** Java major version shipped by Mojang for this game version. */
    public int javaMajor() { return javaMajor; }

    public boolean supported() { return this != UNKNOWN; }

    public static GameVersion fromId(String id) {
        if (id == null) return UNKNOWN;
        for (GameVersion v : values()) if (v.id.equals(id)) return v;
        return UNKNOWN;
    }
}
