package com.kindinject.modules.render;

import com.kindinject.client.ClientLogger;
import com.kindinject.client.module.Category;
import com.kindinject.client.module.Module;
import com.kindinject.modules.DemoModule;

import java.util.ArrayList;
import java.util.List;

/**
 * Module slot for the Render category. Future, properly licensed modules are added here.
 * This phase only ships a no-op demo module.
 */
public final class RenderModules {
    private RenderModules() {}

    public static List<Module> create(ClientLogger log, String versionLabel) {
        List<Module> list = new ArrayList<Module>();
        list.add(new DemoModule(Category.RENDER, log));
        list.add(new WatermarkModule(versionLabel));
        list.add(new HUD());
        return list;
    }
}
