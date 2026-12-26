package com.kindinject.modules;

import com.kindinject.client.ClientLogger;
import com.kindinject.client.module.Category;
import com.kindinject.client.module.Module;
import com.kindinject.client.settings.BooleanSetting;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Placeholder module with no effect on the game. Toggling it only writes to the client log and
 * counts state changes, which verifies the ModuleManager lifecycle end to end. Test-only since
 * 2026-12-26: the client no longer ships demo modules.
 */
public class DemoModule extends Module {
    private static final AtomicInteger TOGGLES = new AtomicInteger();
    private final ClientLogger log;
    private int updates;

    public DemoModule(Category category, ClientLogger log) {
        super("Demo Module", "Placeholder that shows the " + category.displayName() + " slot works", category);
        this.log = log;
        addSetting(new BooleanSetting("Example Setting", false));
    }

    @Override
    public boolean isDemo() { return true; }

    @Override
    public String iconId() { return "demo"; }

    /** One demo per category, as the client shipped them before 2026-12-26. */
    public static void registerTestDemos(com.kindinject.client.module.ModuleManager mm) {
        for (Category c : Category.values()) mm.register(new DemoModule(c, ClientLogger.STDOUT));
    }

    public static int toggleCount() { return TOGGLES.get(); }

    public int updates() { return updates; }

    @Override
    public void onEnable() {
        TOGGLES.incrementAndGet();
        updates = 0;
        log.info("Demo Module [" + getCategory().displayName() + "] onEnable (no game effect)");
    }

    @Override
    public void onDisable() {
        TOGGLES.incrementAndGet();
        log.info("Demo Module [" + getCategory().displayName() + "] onDisable after " + updates + " ticks");
    }

    @Override
    public void onUpdate() {
        updates++;
    }
}
