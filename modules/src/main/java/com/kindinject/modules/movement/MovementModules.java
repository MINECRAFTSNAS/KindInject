package com.kindinject.modules.movement;

import com.kindinject.client.ClientLogger;
import com.kindinject.client.module.Category;
import com.kindinject.client.module.Module;

import java.util.ArrayList;
import java.util.List;

/**
 * Module slot for the Movement category. Future, properly licensed modules are added here.
 */
public final class MovementModules {
    private MovementModules() {}

    public static List<Module> create(ClientLogger log) {
        List<Module> list = new ArrayList<Module>();
        list.add(new Sprint());
        list.add(new Blink());
        return list;
    }
}
