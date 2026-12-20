package com.kindinject.modules.combat;

import com.kindinject.client.ClientLogger;
import com.kindinject.client.module.Category;
import com.kindinject.client.module.Module;
import com.kindinject.modules.DemoModule;

import java.util.ArrayList;
import java.util.List;

/**
 * Module slot for the Combat category. Future, properly licensed modules are added here.
 * This phase only ships a no-op demo module.
 */
public final class CombatModules {
    private CombatModules() {}

    public static List<Module> create(ClientLogger log) {
        List<Module> list = new ArrayList<Module>();
        list.add(new DemoModule(Category.COMBAT, log));
        return list;
    }
}
