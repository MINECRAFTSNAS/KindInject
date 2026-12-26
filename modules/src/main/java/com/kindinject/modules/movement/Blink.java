package com.kindinject.modules.movement;

import com.kindinject.client.Client;
import com.kindinject.client.management.BlinkManager;
import com.kindinject.client.module.Category;
import com.kindinject.client.module.Module;
import com.kindinject.client.settings.ModeSetting;
import com.kindinject.client.settings.NumberSetting;

public class Blink extends Module {

    private final ModeSetting mode = addSetting(
            new ModeSetting("Mode", "Default", "Default", "Pulse").dropdown()
    );

    private final NumberSetting ticks = addSetting(
            new NumberSetting("Ticks", 20, 0, 1200, 1)
    );

    public Blink() {
        super("Blink", "Holds outgoing packets", Category.MOVEMENT, false);
    }

    @Override
    public void onEnable() {
        BlinkManager bm = Client.get().blinkManager();
        bm.setBlinkState(true, BlinkManager.BlinkModules.BLINK);
    }

    @Override
    public void onDisable() {
        BlinkManager bm = Client.get().blinkManager();
        bm.setBlinkState(false, BlinkManager.BlinkModules.BLINK);
    }

    @Override
    public void onUpdate() {
        if (Client.get().gameBridge() != null && Client.get().gameBridge().isPlayerDead()){
            setEnabled(false);
            return;
        }

        BlinkManager bm = Client.get().blinkManager();

        if (!BlinkManager.BlinkModules.BLINK.equals(bm.getBlinkModules())) {
            setEnabled(false);
            return;
        }

        int limit = (int) ticks.get().doubleValue();
        if (limit > 0 && bm.countMovement() > limit) {
            if ("Default".equals(mode.get())) {
                setEnabled(false);
            } else {
                setEnabled(false);
                setEnabled(true);
            }
        }
    }
}