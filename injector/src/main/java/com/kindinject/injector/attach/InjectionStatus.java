package com.kindinject.injector.attach;

public enum InjectionStatus {
    IDLE("Idle"),
    SCANNING("Scanning processes"),
    TARGET_SELECTED("Target selected"),
    VALIDATING("Validating target"),
    ATTACHING("Attaching to JVM"),
    LOADING_AGENT("Loading agent"),
    INITIALIZING("Agent initialization"),
    DETECTING_MINECRAFT("Detecting Minecraft"),
    REGISTERING_HOOKS("Registering hooks"),
    INITIALIZING_CLICKGUI("Initializing ClickGUI"),
    VERIFYING("Verifying"),
    READY("Ready"),
    FAILED("Failed");

    private final String title;
    InjectionStatus(String title) { this.title = title; }
    public String title() { return title; }
    public boolean terminal() { return this == READY || this == FAILED; }
}
