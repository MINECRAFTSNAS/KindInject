package com.kindinject.modules.movement;

import com.kindinject.client.Client;
import com.kindinject.client.game.GameBridge;
import com.kindinject.client.module.Category;
import com.kindinject.client.module.Module;

/**
 * Keeps the sprint key held while enabled. Follows Myau's Sprint (used with permission).
 * Myau's fov-fix is left out: it needs a hook on the FOV calculation that we do not have yet.
 */
public class Sprint extends Module {

    public Sprint() {
        super("Sprint", "Always sprint", Category.MOVEMENT, false);
    }

    private static GameBridge bridge() {
        Client c = Client.get();
        return c == null ? null : c.gameBridge();
    }

    /** Called every game tick while the module is enabled (replaces Myau's onTick PRE). */
    @Override
    public void onUpdate() {
        GameBridge b = bridge();
        if (b != null && b.isInWorld()) b.setSprintKeyDown(true);
    }

    @Override
    public void onEnable() {}

    @Override
    public void onDisable() {
        GameBridge b = bridge();
        if (b != null) b.setSprintKeyDown(false);
    }
}