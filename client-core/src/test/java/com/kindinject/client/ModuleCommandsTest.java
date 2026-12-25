package com.kindinject.client;

import com.kindinject.client.event.ChatSendEvent;
import com.kindinject.client.game.GameBridge;
import com.kindinject.client.module.Category;
import com.kindinject.client.module.Module;
import com.kindinject.client.settings.BooleanSetting;
import com.kindinject.client.settings.ModeSetting;
import com.kindinject.client.settings.NumberSetting;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** .toggle / .hide / .show / .help and ".<module> <setting> <value>" (Myau command structure). */
class ModuleCommandsTest {
    @TempDir File dir;
    final List<String> printed = new ArrayList<>();
    Client client;
    Demo demo;

    static final class Demo extends Module {
        final BooleanSetting flag = addSetting(new BooleanSetting("Bar", true));
        final ModeSetting pos = addSetting(new ModeSetting("Position X", "Left", "Left", "Right"));
        final NumberSetting bg = addSetting(new NumberSetting("Background", 25, 0, 100, 1));
        Demo() { super("Demo", "", Category.RENDER); }
        public void onEnable() {}
        public void onDisable() {}
    }

    @BeforeEach
    void setUp() {
        Client.resetForTests();
        client = Client.create(new ClientContext(com.kindinject.common.GameVersion.V1_8_9, "8", dir, ClientLogger.STDOUT));
        client.setGameBridge(new GameBridge() {
            public boolean isInWorld() { return true; }
            public void printChat(String text) { printed.add(text); }
            public void sendChat(String text) {}
        });
        demo = new Demo();
        client.modules().register(demo);
    }

    @AfterEach
    void tearDown() { Client.release(); }

    private void send(String line) { client.eventBus().post(new ChatSendEvent(line)); }

    @Test
    void toggleAndExplicitState() {
        send(".t demo");
        assertTrue(demo.isEnabled());
        send(".toggle Demo on");
        assertTrue(demo.isEnabled());
        send(".toggle Demo off");
        assertFalse(demo.isEnabled());
    }

    @Test
    void hideAndShow() {
        send(".hide Demo");
        assertTrue(demo.isHidden());
        send(".show demo");
        assertFalse(demo.isHidden());
        send(".h *");
        assertTrue(demo.isHidden());
        send(".unhide *");
        assertFalse(demo.isHidden());
    }

    @Test
    void moduleSettingsByName() {
        send(".demo positionx right");
        assertEquals("Right", demo.pos.get());
        send(".demo background 60%");
        assertEquals(60.0, demo.bg.get());
        send(".demo bar");
        assertFalse(demo.flag.get());
        send(".demo bar on");
        assertTrue(demo.flag.get());
        printed.clear();
        send(".demo");
        assertEquals(4, printed.size());
        printed.clear();
        send(".demo nothing");
        assertTrue(printed.get(0).contains("has no setting"));
    }

    @Test
    void helpListsCommandsButNotModuleCommand() {
        send(".help");
        String all = String.join("\n", printed);
        assertTrue(all.contains(".toggle"));
        assertTrue(all.contains(".hide"));
        assertTrue(all.contains(".bind"));
    }

    @Test
    void hiddenStateIsSavedInConfig() {
        send(".hide Demo");
        assertTrue(client.config().save("hiddentest").ok);
        send(".show Demo");
        assertFalse(demo.isHidden());
        assertTrue(client.config().load("hiddentest").ok);
        assertTrue(demo.isHidden());
        client.config().reset();
        assertFalse(demo.isHidden());
    }

    @Test
    void unavailableModuleStaysOff() {
        client.modules().markUnavailable(demo, "no hook");
        assertFalse(demo.isAvailable());
        send(".toggle Demo");
        assertFalse(demo.isEnabled());
        send(".Demo Bar false");
        assertTrue(demo.flag.get());
        client.modules().setEnabled(demo, true);
        assertFalse(demo.isEnabled());
        java.util.Map<String, Object> root = client.config().snapshot();
        @SuppressWarnings("unchecked") java.util.Map<String, Object> e =
                (java.util.Map<String, Object>) ((java.util.Map<String, Object>) root.get("modules")).get(demo.id());
        e.put("enabled", true);
        client.config().apply(root);
        assertFalse(demo.isEnabled());
    }
}
