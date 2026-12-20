package com.kindinject.modules;

import com.kindinject.client.ClientLogger;
import com.kindinject.client.module.Module;
import com.kindinject.client.module.ModuleManager;
import com.kindinject.modules.combat.CombatModules;
import com.kindinject.modules.movement.MovementModules;
import com.kindinject.modules.other.OtherModules;
import com.kindinject.modules.player.PlayerModules;
import com.kindinject.modules.render.RenderModules;

import java.util.ArrayList;
import java.util.List;

public final class DefaultModules {
    private DefaultModules() {}

    public static int registerAll(ModuleManager manager, ClientLogger log, String versionLabel) {
        List<Module> all = new ArrayList<Module>();
        all.addAll(CombatModules.create(log));
        all.addAll(MovementModules.create(log));
        all.addAll(PlayerModules.create(log));
        all.addAll(RenderModules.create(log, versionLabel));
        all.addAll(OtherModules.create(log));
        for (Module m : all) manager.register(m);
        return all.size();
    }
}
