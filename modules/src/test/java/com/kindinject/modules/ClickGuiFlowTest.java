package com.kindinject.modules;

import com.kindinject.clickgui.ClickGUI;
import com.kindinject.clickgui.ClickGUIManager;
import com.kindinject.clickgui.GuiRenderer;
import com.kindinject.clickgui.Theme;
import com.kindinject.client.ClientLogger;
import com.kindinject.client.EventBus;
import com.kindinject.client.event.Render2DEvent;
import com.kindinject.client.event.TickEvent;
import com.kindinject.client.module.Category;
import com.kindinject.client.module.Module;
import com.kindinject.client.module.ModuleManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** ClickGUI + ModuleManager logic without a game: tabs, toggling, drag, debounce, config. */
class ClickGuiFlowTest {

    static final class FakeRenderer implements GuiRenderer {
        int rects, texts;
        final List<String> strings = new ArrayList<>();
        public int screenWidth() { return 854; }
        public int screenHeight() { return 480; }
        public void rect(int x1, int y1, int x2, int y2, int argb) { rects++; }
        public void text(String t, int x, int y, int argb, boolean shadow) { texts++; strings.add(t); }
        public int textWidth(String t) { return t.length() * 6; }
        public int fontHeight() { return 9; }
    }

    static final class FakeHost implements ClickGUIManager.ScreenHost {
        boolean open, otherScreen;
        public void open() { open = true; }
        public void close() { open = false; }
        public boolean isOpen() { return open; }
        public boolean canOpen() { return !otherScreen; }
    }

    private static ModuleManager modules() {
        ModuleManager mm = new ModuleManager(new EventBus(null));
        DefaultModules.registerAll(mm, ClientLogger.STDOUT, "1.8.9");
        return mm;
    }

    @Test
    void everyCategoryHasModules() {
        ModuleManager mm = modules();
        for (Category c : Category.values()) assertFalse(mm.byCategory(c).isEmpty(), c.name());
        assertEquals(5, Category.values().length);
    }

    @Test
    void toggleOpenCloseWithDebounce() {
        ClickGUIManager m = new ClickGUIManager(modules(), Theme.load(), "1.8.9");
        FakeHost host = new FakeHost();
        m.register(host);
        assertTrue(m.isRegistered());
        long t = 1_000_000_000L;
        m.requestToggle();
        assertTrue(m.processToggle(t));
        assertTrue(host.open);
        m.requestToggle();
        assertFalse(m.processToggle(t + 50_000_000L), "repeat within debounce must be ignored");
        assertTrue(host.open);
        m.requestToggle();
        assertTrue(m.processToggle(t + 400_000_000L));
        assertFalse(host.open);
        host.otherScreen = true; // chat / inventory open: do not steal the screen
        m.requestToggle();
        assertFalse(m.processToggle(t + 900_000_000L));
        assertFalse(host.open);
    }

    @Test
    void tabsModulesAndDrag() {
        ModuleManager mm = modules();
        ClickGUIManager m = new ClickGUIManager(mm, Theme.load(), "1.21.11");
        m.register(new FakeHost());
        ClickGUI gui = m.gui();
        FakeRenderer r = new FakeRenderer();
        gui.onOpen();
        gui.render(r, 0, 0, 1_000_000_000L);
        assertTrue(r.rects > 10 && r.strings.contains("CLIENT") && r.strings.contains("RIGHT SHIFT") && r.strings.contains("1.21.11"));
        for (Category c : Category.values()) assertTrue(r.strings.contains(c.displayName().toUpperCase()));
        assertTrue(gui.width() < r.screenWidth(), "GUI must not cover the whole screen");

        int x = gui.x(), y = gui.y(), w = gui.width();
        int tabY = y + 24 + 4, tabW = (w - 16) / 5;
        assertTrue(gui.mouseClicked(x + 8 + tabW * 1 + tabW / 2.0, tabY + 5, 0));
        assertEquals(Category.MOVEMENT, gui.selected());

        int listY = tabY + 20 + 6 + 9 + 5;
        Module first = mm.byCategory(Category.MOVEMENT).get(0);
        assertFalse(first.isEnabled());
        int before = DemoModule.toggleCount();
        gui.mouseClicked(x + 8 + 5, listY + 5, 0);
        assertTrue(first.isEnabled(), "click on the first row toggles it");
        assertEquals(before + 1, DemoModule.toggleCount());
        mm.toggle(first);
        assertFalse(first.isEnabled());

        // drag the window by its header
        assertTrue(gui.mouseClicked(x + 40, y + 5, 0));
        assertTrue(gui.dragging());
        assertTrue(gui.mouseDragged(x + 10, y + 5, 0));
        assertTrue(gui.mouseReleased(x + 10, y + 5, 0));
        assertEquals(x - 30, gui.x());
        // clicks outside fall through to the game
        assertFalse(gui.mouseClicked(1, r.screenHeight() - 1, 0));
    }

    @Test
    void enabledModulesReceiveRealEventsOnly() {
        EventBus bus = new EventBus(null);
        ModuleManager mm = new ModuleManager(bus);
        DefaultModules.registerAll(mm, ClientLogger.STDOUT, "1.8.9");
        DemoModule demo = (DemoModule) mm.byCategory(Category.COMBAT).get(0);
        bus.post(new TickEvent(1));
        assertEquals(0, demo.updates());
        mm.setEnabled(demo, true);
        bus.post(new TickEvent(2));
        bus.post(new TickEvent(3));
        assertEquals(2, demo.updates());
        FakeRenderer r = new FakeRenderer();
        Module watermark = mm.get("HUD Watermark");
        assertNotNull(watermark);
        mm.setEnabled(watermark, true);
        bus.post(new Render2DEvent(null, r));
        assertTrue(r.strings.contains("KindInject 1.8.9"));
    }

    @Test
    void configRoundTrip(@TempDir File dir) throws Exception {
        ModuleManager a = modules();
        Module m = a.byCategory(Category.PLAYER).get(0);
        a.setEnabled(m, true);
        File f = new File(dir, "kindinject/modules.properties");
        a.save(f);
        ModuleManager b = modules();
        assertTrue(b.load(f).isEmpty());
        assertTrue(b.get(m.id()).isEnabled());
    }
}
