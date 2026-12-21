package com.kindinject.client;

import com.kindinject.common.GameVersion;

import java.io.File;

/** Immutable facts about the environment the client runs in. */
public final class ClientContext {
    private final GameVersion version;
    private final String javaVersion;
    private final File gameDir;
    private final ClientLogger logger;

    public ClientContext(GameVersion version, String javaVersion, File gameDir, ClientLogger logger) {
        this.version = version;
        this.javaVersion = javaVersion;
        this.gameDir = gameDir;
        this.logger = logger;
    }

    public GameVersion version() { return version; }
    public String javaVersion() { return javaVersion; }
    public File gameDir() { return gameDir; }
    public ClientLogger logger() { return logger; }
    public File dataDir() { return new File(gameDir, "kindinject"); }
    /** Legacy 0.1.0 config, imported once into config/default.json. */
    public File configFile() { return new File(dataDir(), "modules.properties"); }
}
