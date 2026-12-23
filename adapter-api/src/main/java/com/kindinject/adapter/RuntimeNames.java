package com.kindinject.adapter;

/**
 * Which names the game's classes carry at runtime. The same game version can run with different
 * names depending on how it was launched:
 * <ul>
 *   <li>{@link #OBFUSCATED}: vanilla launcher, OptiFine standalone (LaunchWrapper keeps Mojang's obfuscated names)</li>
 *   <li>{@link #SRG}: Forge 1.8.9 (MCP class names + SRG member names, e.g. {@code func_71410_x})</li>
 *   <li>{@link #MOJANG}: Forge 1.20.6+ / NeoForge (Mojang's official names, e.g. {@code Minecraft.tick})</li>
 * </ul>
 */
public enum RuntimeNames {
    OBFUSCATED("obfuscated"),
    SRG("SRG (Forge)"),
    MOJANG("Mojang official (Forge)");

    private final String label;

    RuntimeNames(String label) { this.label = label; }

    public String label() { return label; }
}
