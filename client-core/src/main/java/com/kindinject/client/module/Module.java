package com.kindinject.client.module;

import com.kindinject.client.settings.Setting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Base class for client modules. Lifecycle methods run on the game thread.
 * Gameplay-affecting modules are intentionally not part of this phase.
 */
public abstract class Module {

    private final String name;
    private final String description;
    private final Category category;
    private final List<Setting<?>> settings = new ArrayList<Setting<?>>();
    private volatile boolean enabled;
    private int keyBind = -1;

    protected Module(String name, String description, Category category) {
        if (name == null || name.trim().isEmpty()) throw new IllegalArgumentException("Module name required");
        if (category == null) throw new IllegalArgumentException("Category required");
        this.name = name;
        this.description = description == null ? "" : description;
        this.category = category;
    }

    public abstract void onEnable();

    public abstract void onDisable();

    public void onUpdate() {}

    public void onRender2D() {}

    public void onRender3D() {}

    /** Called with the Render2D event's renderer (a clickgui GuiRenderer) when available. */
    public void onRender2D(Object renderer) { onRender2D(); }

    protected <S extends Setting<?>> S addSetting(S s) {
        settings.add(s);
        return s;
    }

    public final String getName() { return name; }
    public final String getDescription() { return description; }
    public final Category getCategory() { return category; }
    public final List<Setting<?>> getSettings() { return Collections.unmodifiableList(settings); }
    public final boolean isEnabled() { return enabled; }
    /** Portable key code (GLFW numbering, see {@link com.kindinject.client.input.Keys}); -1 = none. */
    public int getKeyBind() { return keyBind; }
    public void setKeyBind(int key) { this.keyBind = key < 0 ? -1 : key; }

    /** Icon id shown on the module card. Defaults to the category icon. */
    public String iconId() { return category.iconId(); }

    /** True for modules that only demonstrate the UI and never change gameplay. */
    public boolean isDemo() { return false; }

    /** Only ModuleManager changes the state so lifecycle and subscriptions stay consistent. */
    final void setEnabledInternal(boolean enabled) { this.enabled = enabled; }

    /** Stable id used in config files. */
    public final String id() {
        return category.name().toLowerCase() + "." + name.replaceAll("[^A-Za-z0-9]+", "_").toLowerCase();
    }
}
