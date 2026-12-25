package com.kindinject.client.module;

import com.kindinject.client.Client;
import com.kindinject.client.input.Keys;
import com.kindinject.client.settings.Setting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Base class for client modules. Lifecycle methods run on the game thread.
 * Gameplay-affecting modules are intentionally not part of this phase.
 * The hidden flag, formatModule(), getSuffix(), toggle() and the getKey/setKey aliases
 * follow Myau's Module (used with permission).
 */
public abstract class Module {

    private final String name;
    private final String description;
    private final Category category;
    private final List<Setting<?>> settings = new ArrayList<Setting<?>>();
    private volatile boolean enabled;
    private int keyBind = Keys.NONE;
    private final boolean defaultHidden;
    private boolean hidden;

    protected Module(String name, String description, Category category) {
        this(name, description, category, false);
    }

    protected Module(String name, String description, Category category, boolean hidden) {
        if (name == null || name.trim().isEmpty()) throw new IllegalArgumentException("Module name required");
        if (category == null) throw new IllegalArgumentException("Category required");
        this.name = name;
        this.description = description == null ? "" : description;
        this.category = category;
        this.hidden = this.defaultHidden = hidden;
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

    /** Portable key code (GLFW numbering, see {@link Keys}); {@link Keys#NONE} (-1) = none. */
    public int getKeyBind() { return keyBind; }
    public void setKeyBind(int key) { this.keyBind = key < 0 ? Keys.NONE : key; }

    /** Same as getKeyBind(), named like Myau. Note: "no key" is Keys.NONE (-1), not 0 as in Myau. */
    public int getKey() { return getKeyBind(); }
    /** Same as setKeyBind(), named like Myau. */
    public void setKey(int key) { setKeyBind(key); }

    /** Hidden modules are left out of the HUD module list (Myau's meaning). */
    public boolean isHidden() { return hidden; }
    public void setHidden(boolean hidden) { this.hidden = hidden; }
    public boolean isDefaultHidden() { return defaultHidden; }

    private volatile String unavailableReason;

    /** Game hook ids this module cannot work without (for example "packet.send"). Empty by default. */
    public String[] requiredHooks() { return new String[0]; }

    /** False when this game cannot run the module; it then stays off and its settings stay closed. */
    public boolean isAvailable() { return unavailableReason == null; }

    /** Why the module is unavailable, or null. */
    public String getUnavailableReason() { return unavailableReason; }

    /** Called by the client when a required hook is missing. Use ModuleManager.markUnavailable. */
    final void setUnavailableInternal(String reason) { this.unavailableReason = reason; }

    /** Extra text shown after the name in the HUD list, such as a mode. Empty by default. */
    public String[] getSuffix() { return new String[0]; }

    /** One chat line like "&l[R] &rSprint &r(&a&lON&r)", with & colour codes. */
    public String formatModule() {
        return String.format(
                "%s%s &r(%s&r)",
                this.keyBind == Keys.NONE ? "" : String.format("&l[%s] &r", Keys.name(this.keyBind)),
                this.name,
                this.enabled ? "&a&lON" : "&c&lOFF"
        );
    }

    /**
     * Turns the module on or off through the ModuleManager, so callbacks, event subscriptions
     * and the toast notification all happen. Do not set the flag directly.
     */
    public void setEnabled(boolean enabled) {
        Client c = Client.get();
        if (c == null) throw new IllegalStateException("Client not initialized");
        c.modules().setEnabled(this, enabled);
    }

    /** Flips the module. @return true when the state actually changed (Myau's meaning). */
    public boolean toggle() {
        boolean wanted = !this.enabled;
        setEnabled(wanted);
        return this.enabled == wanted;
    }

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
