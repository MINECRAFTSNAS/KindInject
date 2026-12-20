package com.kindinject.common;

/**
 * Initialization stages reported by the agent over the handshake channel.
 * Each stage corresponds to real work inside the target JVM.
 */
public enum Stage {
    AGENT_LOADED("Agent loaded", true),
    CLIENT_CORE("Client Core initialized", true),
    VERSION_DETECTED("Minecraft version detected", true),
    ADAPTER_INITIALIZED("Minecraft Adapter loaded", true),
    HOOKS_REGISTERED("Game Hooks registered", true),
    EVENTBUS("EventBus initialized", true),
    MODULES("ModuleManager initialized", true),
    GAME_LOG("Minecraft log bridge", false),
    HOOK_VERIFIED("Hook fired on game thread", true),
    CLICKGUI_REGISTERED("ClickGUI registered", true),
    COMPLETE("Injection completed", true);

    private final String title;
    private final boolean required;

    Stage(String title, boolean required) {
        this.title = title;
        this.required = required;
    }

    public String title() { return title; }

    /** Required stages must all report OK before the injector may show INJECTION SUCCESS. */
    public boolean required() { return required; }
}
