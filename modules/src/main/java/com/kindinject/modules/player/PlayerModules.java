package com.kindinject.modules.player;

import com.kindinject.client.ClientLogger;
import com.kindinject.client.module.Category;
import com.kindinject.client.module.Module;

import java.util.ArrayList;
import java.util.List;

/**
 * Module slot for the Player category. Future, properly licensed modules are added here.
 */
public final class PlayerModules {
    private PlayerModules() {}

    public static List<Module> create(ClientLogger log) {
        List<Module> list = new ArrayList<Module>();
        return list;
    }
}
