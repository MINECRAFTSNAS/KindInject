package com.kindinject.modules;

import com.kindinject.clickgui.ClickGUI;
import com.kindinject.clickgui.ClickGUIManager;
import com.kindinject.clickgui.GuiRenderer;
import com.kindinject.clickgui.Theme;
import com.kindinject.clickgui.Toasts;
import com.kindinject.client.ClientLogger;
import com.kindinject.client.EventBus;
import com.kindinject.client.config.ConfigManager;
import com.kindinject.client.event.Render2DEvent;
import com.kindinject.client.event.TickEvent;
import com.kindinject.client.input.Keys;
import com.kindinject.client.module.Category;
import com.kindinject.client.module.Module;
import com.kindinject.client.module.ModuleManager;
import com.kindinject.modules.other.SettingsShowcaseModule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ClickGUI logic without a game: layout at several resolutions and GUI scales, every control,
 * keyboard handling, scrolling, dragging, animations, toasts and the JSON config. Controls are
 * found through the regions the GUI itself recorded while drawing (ClickGUI.locate).
 */
class ClickGuiFlowTest {

    static final long MS = 1_000_000L;

    static final class FakeRenderer implements GuiRenderer {
        final int w, h, scale;
        int rects, texts, gradients, pushes, pops, layers;
        final List<String> strings = new ArrayList<>();

        FakeRenderer(int w, int h, int scale) { this.w = w; this.h = h; this.scale = scale; }

        public int screenWidth() { return w; }
        public int screenHeight() { return h; }
        public int scaleFactor() { return scale; }
        public void rect(int x1, int y1, int x2, int y2, int argb) { rects++; assertTrue(x2 > x1 && y2 > y1); }
        public void gradient(int x1, int y1, int x2, int y2, int top, int bottom) { gradients++; }
        public void text(String t, int x, int y, int argb, boolean shadow) {
            texts++;
            strings.add(t);
            assertTrue(((argb >>> 24) & 0xFF) >= 12, "nearly transparent text is drawn opaque by 1.8.9: " + t);
        }
        public int textWidth(String t) { return t.length() * 6; }
        public int fontHeight() { return 9; }
        public boolean supportsTransform() { return true; }
        public void pushTransform(float tx, float ty, float s) { pushes++; }
        public void popTransform() { pops++; }
        public void newLayer() { layers++; }
        void clear() { strings.clear(); rects = texts = 0; }
    }

    static final class FakeHost implements ClickGUIManager.ScreenHost {
        boolean open, otherScreen, overlayScreen, pauseParent;
        Object parent;
        int backdrops;
        public void open() { parent = overlayScreen ? "parent" : null; open = true; }
        public void close() { open = false; overlayScreen = parent != null; parent = null; }
        public boolean isOpen() { return open; }
        public boolean canOpen() { return !otherScreen && !open; }
        public boolean canOpenOverScreen() { return overlayScreen && !open; }
        public void renderBackdrop(Object g, float pt) { if (parent != null) backdrops++; }
        public boolean pausesGame() { return parent != null && pauseParent; }
    }

    @Test
    void guiKeyOpensOverAllowedScreensOnlyAndRestoresThem() {
        ModuleManager mm = modules();
        ClickGUIManager m = new ClickGUIManager(mm, Theme.load(), "1.8.9");
        FakeHost host = new FakeHost();
        m.register(host);
        long t = 1_000 * MS;

        host.otherScreen = true; // e.g. chat: no toggle
        m.onScreenKey(Keys.RIGHT_SHIFT);
        assertFalse(m.processToggle(t));
        host.otherScreen = false;

        host.overlayScreen = true; host.pauseParent = true; // ESC menu
        m.onScreenKey(Keys.A);
        assertFalse(m.processToggle(t += 300 * MS), "only the GUI key acts over a screen");
        m.onScreenKey(Keys.RIGHT_SHIFT);
        assertTrue(m.processToggle(t += 300 * MS));
        assertTrue(host.open);
        assertTrue(m.pausesGame(), "follows the ESC menu it was opened over");
        m.renderBackdrop(null, 0f);
        assertEquals(1, host.backdrops);

        m.requestClose();
        boolean closed = false;
        for (int i = 0; i < 30 && !closed; i++) closed = m.processToggle(t += 50 * MS) && !host.open;
        assertTrue(closed);
        assertTrue(host.overlayScreen, "the screen it was opened over is back");
        assertFalse(m.pausesGame());
    }

    private static ModuleManager modules() {
        ModuleManager mm = new ModuleManager(new EventBus(null));
        DefaultModules.registerAll(mm, ClientLogger.STDOUT, "1.8.9");
        DemoModule.registerTestDemos(mm);
        return mm;
    }

    /** Opens the GUI through the real manager path and finishes the open animation. */
    private static long open(ClickGUIManager m, FakeHost host, FakeRenderer r, long t) {
        m.requestToggle();
        assertTrue(m.processToggle(t));
        assertTrue(host.open);
        m.gui().render(r, -1, -1, t);
        m.gui().render(r, -1, -1, t + 400 * MS);
        return t + 400 * MS;
    }

    private static void click(ClickGUI gui, FakeRenderer r, long t, String label, int button) {
        double[] p = reveal(gui, r, t, label);
        assertNotNull(p, "no control '" + label + "' in " + gui.labels());
        assertTrue(gui.mouseClicked(p[0], p[1], button), label);
        gui.mouseReleased(p[0], p[1], button);
        gui.render(r, p[0], p[1], t);
    }

    private static double[] reveal(ClickGUI gui, FakeRenderer r, long t, String label) {
        double[] p = gui.locate(label);
        // controls below the visible part of a list: scroll down until they appear
        for (int i = 0; p == null && i < 40; i++) {
            double[] list = label.startsWith("key:") ? gui.locate("info.list") : gui.locate("settings.list");
            if (list == null) list = gui.locate("list");
            if (list == null) break;
            gui.mouseScrolled(list[0], list[1], -0.5);
            for (int f = 0; f < 6; f++) gui.render(r, -1, -1, t += 60 * MS);
            p = gui.locate(label);
        }
        return p;
    }

    @Test
    void everyCategoryHasModulesAndMetadata() {
        ModuleManager mm = modules();
        assertEquals(5, Category.values().length);
        for (Category c : Category.values()) {
            assertFalse(mm.byCategory(c).isEmpty(), c.name());
            assertFalse(c.description().isEmpty());
            assertFalse(c.iconId().isEmpty());
        }
        for (Module m : mm.all()) assertFalse(m.getName().isEmpty());
    }

    @Test
    void openCloseAnimationDebounceAndToasts() {
        ClickGUIManager m = new ClickGUIManager(modules(), Theme.load(), "1.8.9");
        FakeHost host = new FakeHost();
        m.register(host);
        FakeRenderer r = new FakeRenderer(480, 270, 2);
        long t = 1_000_000_000L;
        m.requestToggle();
        assertTrue(m.processToggle(t));
        assertTrue(host.open);
        assertEquals(0f, m.gui().openProgress(t), 0.01f);
        assertEquals(1f, m.gui().openProgress(t + 230 * MS), 0.01f, "open fade lasts 220 ms");
        m.gui().render(r, -1, -1, t + 100 * MS);
        assertTrue(r.pushes > 0 && r.pushes == r.pops, "open scale uses a balanced transform");
        assertEquals("CLIENT", m.toasts().active().get(0).title);
        assertEquals("ClickGUI opened successfully.", m.toasts().active().get(0).message);

        m.requestToggle();
        assertFalse(m.processToggle(t + 50 * MS), "repeat within debounce must be ignored");
        assertTrue(host.open);

        // second press: fade out first, the screen goes away on the first tick after 180 ms
        m.requestToggle();
        long c = t + 500 * MS;
        assertTrue(m.processToggle(c));
        assertTrue(host.open, "still fading out");
        assertTrue(m.gui().isClosing());
        assertFalse(m.processToggle(c + 100 * MS));
        assertTrue(host.open);
        assertTrue(m.processToggle(c + 200 * MS));
        assertFalse(host.open);
        m.onScreenClosed();
        assertFalse(m.gui().isClosing());
        assertEquals("ClickGUI closed.", m.toasts().active().get(m.toasts().active().size() - 1).message);

        host.otherScreen = true; // chat / inventory open: do not steal the screen
        m.requestToggle();
        assertFalse(m.processToggle(c + 900 * MS));
        assertFalse(host.open);
    }

    @Test
    void layoutAdaptsToResolutionAndGuiScale() {
        int[][] screens = { { 960, 540, 1 }, { 480, 270, 2 }, { 427, 240, 3 }, { 320, 180, 4 }, { 1280, 720, 1 }, { 640, 360, 3 } };
        for (int[] s : screens) {
            ClickGUIManager m = new ClickGUIManager(modules(), Theme.load(), "1.21.11");
            FakeHost host = new FakeHost();
            m.register(host);
            FakeRenderer r = new FakeRenderer(s[0], s[1], s[2]);
            open(m, host, r, 1_000_000_000L);
            ClickGUI g = m.gui();
            String at = s[0] + "x" + s[1] + "@" + s[2];
            assertTrue(g.x() >= 0 && g.y() >= 0 && g.x() + g.width() <= s[0] && g.y() + g.height() <= s[1], "inside screen " + at);
            int realW = g.width() * s[2], realH = g.height() * s[2];
            // real pixel limits apply where they fit; at GUI scale 3-4 the usable minimum wins
            if (s[2] <= 2 && s[0] * s[2] >= 1000) assertTrue(realW >= 750 && realW <= 1110, "760..1100 px wide " + at + ": " + realW);
            if (s[2] <= 2 && s[1] * s[2] >= 700) assertTrue(realH >= 470 && realH <= 730, "480..720 px high " + at + ": " + realH);
            assertTrue(g.width() < s[0], "never covers the whole screen " + at);
            for (Category c : Category.values()) assertNotNull(g.locate("cat:" + c.name()), at);
            assertNull(g.locate("cfg.save"), "config buttons moved to the .config command " + at);
            assertNotNull(g.locate("close"), at);
            assertTrue(r.strings.contains("CLIENT") && (r.strings.contains("Client Information") || r.strings.contains("Client Info")), at);
        }
    }

    @Test
    void categoriesModulesSwitchInfoAndDrag() {
        ModuleManager mm = modules();
        ClickGUIManager m = new ClickGUIManager(mm, Theme.load(), "1.21.11");
        FakeHost host = new FakeHost();
        m.register(host);
        FakeRenderer r = new FakeRenderer(480, 270, 2);
        long t = open(m, host, r, 1_000_000_000L);
        ClickGUI gui = m.gui();

        for (Category c : Category.values()) {
            click(gui, r, t += 10 * MS, "cat:" + c.name(), 0);
            assertEquals(c, gui.selected());
            gui.render(r, -1, -1, t += 300 * MS);
            for (Module mod : mm.byCategory(c)) assertNotNull(gui.locate("card:" + mod.id()), mod.id());
            assertTrue(r.strings.contains(c.displayName()));
        }

        click(gui, r, t += 10 * MS, "cat:MOVEMENT", 0);
        Module demo = null;
        for (Module x : mm.byCategory(Category.MOVEMENT)) if (x instanceof DemoModule) demo = x;
        int before = DemoModule.toggleCount();
        click(gui, r, t += 10 * MS, "switch:" + demo.id(), 0);
        assertTrue(demo.isEnabled());
        assertEquals(before + 1, DemoModule.toggleCount());
        click(gui, r, t += 10 * MS, "switch:" + demo.id(), 0);
        assertFalse(demo.isEnabled());

        r.clear();
        click(gui, r, t += 10 * MS, "card:" + demo.id(), 0);
        assertSame(demo, gui.selectedModule());
        assertTrue(r.strings.contains("Module Info") && r.strings.contains("Disabled") && r.strings.contains("Movement"));
        assertNull(gui.locate("gear:" + mm.get("HUD Watermark").id()), "watermark is in Render");

        // right click opens the settings panel; Esc returns to the list
        click(gui, r, t += 10 * MS, "card:" + demo.id(), 1);
        assertSame(demo, gui.settingsModule());
        assertTrue(gui.keyPressed(Keys.ESCAPE));
        assertNull(gui.settingsModule());
        gui.render(r, -1, -1, t += 300 * MS);
        click(gui, r, t += 10 * MS, "info.clear", 0);
        assertNull(gui.selectedModule());

        // drag by the header
        int x = gui.x(), y = gui.y();
        double[] d = gui.locate("drag");
        assertTrue(gui.mouseClicked(d[0], d[1], 0));
        assertTrue(gui.dragging());
        assertTrue(gui.mouseDragged(d[0] - 30, d[1] + 5, 0));
        assertTrue(gui.mouseReleased(d[0] - 30, d[1] + 5, 0));
        assertEquals(x - 30, gui.x());
        assertEquals(y + 5, gui.y());
        gui.render(r, -1, -1, t += 10 * MS);
        assertEquals(x - 30, gui.x(), "position survives the next frame");

        // clicks outside the window are not consumed
        assertFalse(gui.mouseClicked(1, r.screenHeight() - 1, 0));
    }

    @Test
    void moduleListScrollsWithWheel() {
        ModuleManager mm = modules();
        for (int i = 0; i < 12; i++) {
            mm.register(new Module("Extra " + i, "Test module " + i, Category.PLAYER) {
                public void onEnable() {}
                public void onDisable() {}
            });
        }
        ClickGUIManager m = new ClickGUIManager(mm, Theme.load(), "1.8.9");
        FakeHost host = new FakeHost();
        m.register(host);
        FakeRenderer r = new FakeRenderer(480, 270, 2);
        long t = open(m, host, r, 1_000_000_000L);
        ClickGUI gui = m.gui();
        click(gui, r, t += 10 * MS, "cat:PLAYER", 0);
        gui.render(r, -1, -1, t += 300 * MS);
        assertTrue(gui.maxScroll(Category.PLAYER) > 0);
        assertNull(gui.locate("card:player.extra_11"), "last card starts below the view");
        double[] list = gui.locate("list");
        for (int i = 0; i < 30; i++) gui.mouseScrolled(list[0], list[1], -1);
        for (int i = 0; i < 10; i++) gui.render(r, list[0], list[1], t += 100 * MS);
        assertEquals(gui.maxScroll(Category.PLAYER), gui.scroll(Category.PLAYER), 0.01f, "clamped at the end");
        assertNotNull(gui.locate("card:player.extra_11"));
        assertNull(gui.locate("card:player.demo_module"), "scrolled-away cards cannot be clicked");
        // 1.8.9 sends wheel events without coordinates
        assertTrue(gui.mouseScrolled(-1, -1, 30));
        for (int i = 0; i < 10; i++) gui.render(r, list[0], list[1], t += 100 * MS);
        assertEquals(0f, gui.scroll(Category.PLAYER), 0.01f);
    }

    @Test
    void settingsPanelEditsRealSettings() {
        ModuleManager mm = modules();
        ClickGUIManager m = new ClickGUIManager(mm, Theme.load(), "1.21.11");
        FakeHost host = new FakeHost();
        m.register(host);
        FakeRenderer r = new FakeRenderer(640, 360, 2);
        long t = open(m, host, r, 1_000_000_000L);
        ClickGUI gui = m.gui();
        SettingsShowcaseModule s = (SettingsShowcaseModule) mm.get("Settings Showcase");
        click(gui, r, t += 10 * MS, "cat:OTHER", 0);
        gui.render(r, -1, -1, t += 300 * MS);
        click(gui, r, t += 10 * MS, "gear:" + s.id(), 0);
        assertSame(s, gui.settingsModule());
        gui.render(r, -1, -1, t += 300 * MS);

        // boolean
        click(gui, r, t += 10 * MS, "set:Show Label", 0);
        assertFalse(s.showLabel.get());

        // slider: press at the left end, drag to the right end
        double[] sl = gui.locate("set:Opacity");
        gui.mouseClicked(sl[2] + 4, sl[1], 0);
        assertEquals(0, s.opacity.get(), 0.001);
        gui.mouseDragged(sl[4], sl[1], 0);
        assertEquals(100, s.opacity.get(), 0.001);
        gui.mouseReleased(sl[4], sl[1], 0);
        gui.render(r, -1, -1, t += 10 * MS);

        // integer input: type, Enter commits; out of range is clamped; letters ignored
        click(gui, r, t += 10 * MS, "set:Count", 0);
        assertSame(s.count, gui.editing());
        for (int i = 0; i < 4; i++) gui.keyPressed(Keys.BACKSPACE);
        for (char ch : "4x2".toCharArray()) gui.charTyped(ch);
        gui.keyPressed(Keys.ENTER);
        assertEquals(42, s.count.get(), 0.001);
        assertNull(gui.editing());
        click(gui, r, t += 10 * MS, "set:Count", 0);
        for (int i = 0; i < 4; i++) gui.keyPressed(Keys.BACKSPACE);
        for (char ch : "999".toCharArray()) gui.charTyped(ch);
        gui.keyPressed(Keys.ENTER);
        assertEquals(64, s.count.get(), 0.001);
        click(gui, r, t += 10 * MS, "step+:Count", 0);
        assertEquals(64, s.count.get(), 0.001);
        click(gui, r, t += 10 * MS, "step-:Count", 0);
        assertEquals(63, s.count.get(), 0.001);

        // decimal input: one decimal point, Esc cancels
        click(gui, r, t += 10 * MS, "set:Scale", 0);
        for (int i = 0; i < 6; i++) gui.keyPressed(Keys.BACKSPACE);
        for (char ch : "2.5.5".toCharArray()) gui.charTyped(ch);
        gui.keyPressed(Keys.ENTER);
        assertEquals(2.55, s.scale.get(), 0.0001);
        click(gui, r, t += 10 * MS, "set:Scale", 0);
        gui.charTyped('1');
        assertTrue(gui.keyPressed(Keys.ESCAPE));
        assertEquals(2.55, s.scale.get(), 0.0001);
        assertSame(s, gui.settingsModule(), "Esc only left the input");

        // dropdown
        click(gui, r, t += 10 * MS, "set:Layout", 0);
        assertSame(s.layout, gui.openDropdown());
        click(gui, r, t += 10 * MS, "opt:Layout:Spacious", 0);
        assertEquals("Spacious", s.layout.get());
        assertNull(gui.openDropdown());

        // mode selector
        click(gui, r, t += 10 * MS, "seg:Style:Outline", 0);
        assertEquals("Outline", s.style.get());

        // color picker: open, pick from the saturation/value square, hue bar, alpha bar
        int before = s.color.get();
        click(gui, r, t += 10 * MS, "set:Accent Color", 0);
        assertSame(s.color, gui.openColor());
        double[] sv = reveal(gui, r, t += 10 * MS, "color.sv");
        gui.mouseClicked(sv[2] + 1, sv[3] + 1, 0); // top-left: saturation 0, value 1 -> white
        gui.mouseReleased(sv[2] + 1, sv[3] + 1, 0);
        assertNotEquals(before, s.color.get());
        for (int sh = 0; sh <= 16; sh += 8) assertTrue(((s.color.get() >> sh) & 0xFF) > 0xE8, "near white");
        gui.render(r, -1, -1, t += 10 * MS);
        double[] al = reveal(gui, r, t += 10 * MS, "color.alpha");
        int alphaBefore = (s.color.get() >>> 24) & 0xFF;
        gui.mouseClicked(al[0], al[5] - 1, 0);
        gui.mouseDragged(al[0], al[5] + 200, 0); // dragging past the end clamps to fully transparent
        gui.mouseReleased(al[0], al[5] + 200, 0);
        assertTrue(alphaBefore > 200);
        assertEquals(0, (s.color.get() >>> 24) & 0xFF, "alpha bar end = transparent");
        assertTrue(gui.keyPressed(Keys.ESCAPE));
        assertNull(gui.openColor());

        // keybind selector: click, press a key; Backspace clears; Esc cancels
        gui.render(r, -1, -1, t += 10 * MS);
        click(gui, r, t += 10 * MS, "set:Action Key", 0);
        assertTrue(gui.capturingKey());
        assertTrue(gui.keyPressed(Keys.A + ('G' - 'A')));
        assertEquals("G", s.actionKey.keyName());
        click(gui, r, t += 10 * MS, "set:Action Key", 0);
        gui.keyPressed(Keys.BACKSPACE);
        assertEquals(Keys.NONE, (int) s.actionKey.get());

        // settings panel scrolls when it does not fit
        gui.render(r, -1, -1, t += 10 * MS);
        double[] sl2 = gui.locate("settings.list");
        assertNotNull(sl2);

        // Esc: back to the module list, then close the GUI (fade-out)
        assertTrue(gui.keyPressed(Keys.ESCAPE));
        assertNull(gui.settingsModule());
        assertTrue(gui.keyPressed(Keys.ESCAPE));
        assertTrue(gui.isClosing());
    }

    @Test
    void settingsListScrollsOnSmallScreens() {
        ModuleManager mm = modules();
        ClickGUIManager m = new ClickGUIManager(mm, Theme.load(), "1.8.9");
        FakeHost host = new FakeHost();
        m.register(host);
        FakeRenderer r = new FakeRenderer(320, 180, 4);
        long t = open(m, host, r, 1_000_000_000L);
        ClickGUI gui = m.gui();
        gui.select(Category.OTHER);
        gui.openSettings(mm.get("Settings Showcase"));
        gui.render(r, -1, -1, t += 300 * MS);
        assertNull(gui.locate("set:Action Key"), "last row is below the view");
        double[] list = gui.locate("settings.list");
        for (int i = 0; i < 20; i++) gui.mouseScrolled(list[0], list[1], -1);
        for (int i = 0; i < 10; i++) gui.render(r, -1, -1, t += 100 * MS);
        assertNotNull(gui.locate("set:Action Key"));
    }

    @Test
    void keybindsGuiKeyAndModuleKeys() {
        ModuleManager mm = modules();
        ClickGUIManager m = new ClickGUIManager(mm, Theme.load(), "1.21.11");
        FakeHost host = new FakeHost();
        m.register(host);
        FakeRenderer r = new FakeRenderer(480, 270, 2);
        long t = open(m, host, r, 1_000_000_000L);
        ClickGUI gui = m.gui();

        // rebind the GUI key from Client Information
        click(gui, r, t += 10 * MS, "key:GUI Key", 0);
        assertTrue(gui.capturingKey());
        assertTrue(gui.keyPressed(Keys.ESCAPE), "Esc cancels capture");
        assertFalse(gui.capturingKey());
        assertFalse(gui.isClosing());
        click(gui, r, t += 10 * MS, "key:GUI Key", 0);
        gui.keyPressed(Keys.F1 + 5);
        assertEquals(Keys.F1 + 5, m.guiKey());
        assertTrue(gui.keyPressed(Keys.F1 + 5), "the new key closes the open GUI");
        assertTrue(gui.isClosing());
        assertTrue(m.processToggle(t + 1000 * MS));
        assertFalse(host.open);
        m.onScreenClosed();

        // world keys: new GUI key opens, old one does nothing; module keybind toggles the module
        m.onWorldKey(Keys.RIGHT_SHIFT);
        assertFalse(m.processToggle(t + 2000 * MS));
        Module demo = mm.byCategory(Category.COMBAT).get(0);
        demo.setKeyBind(Keys.A + ('K' - 'A'));
        m.onWorldKey(Keys.A + ('K' - 'A'));
        assertTrue(demo.isEnabled());
        m.onWorldKey(Keys.F1 + 5);
        assertTrue(m.processToggle(t + 3000 * MS));
        assertTrue(host.open, "GUI key still works after closing");

        // module keybind from Module Info
        gui.render(r, -1, -1, t += 4000 * MS);
        click(gui, r, t += 10 * MS, "card:" + demo.id(), 0);
        click(gui, r, t += 10 * MS, "key:Keybind", 0);
        gui.keyPressed(Keys.A + ('J' - 'A'));
        assertEquals(Keys.A + ('J' - 'A'), demo.getKeyBind());
    }

    @Test
    void configSaveLoadResetAndRecovery(@TempDir File dir) throws Exception {
        ModuleManager a = modules();
        ClickGUIManager ga = new ClickGUIManager(a, Theme.load(), "1.8.9");
        ConfigManager ca = new ConfigManager(a, dir, ClientLogger.STDOUT);
        ga.attachConfig(ca);
        FakeHost host = new FakeHost();
        ga.register(host);
        FakeRenderer r = new FakeRenderer(480, 270, 2);
        long t = open(ga, host, r, 1_000_000_000L);
        ClickGUI gui = ga.gui();

        SettingsShowcaseModule s = (SettingsShowcaseModule) a.get("Settings Showcase");
        Module demo = a.byCategory(Category.PLAYER).get(0);
        a.setEnabled(demo, true);
        demo.setKeyBind(Keys.A + 1);
        s.opacity.set(33.0);
        s.layout.set("Compact");
        s.color.set(0x80123456);
        s.actionKey.set(Keys.F1);
        gui.select(Category.RENDER);
        double[] d = gui.locate("drag");
        gui.mouseClicked(d[0], d[1], 0);
        gui.mouseDragged(d[0] - 20, d[1] - 10, 0);
        gui.mouseReleased(d[0] - 20, d[1] - 10, 0);
        ga.setGuiKey(Keys.F1 + 7);
        assertTrue(ca.save().ok);
        File f = new File(dir, "config/default.json");
        assertTrue(f.isFile());
        String json = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
        assertTrue(json.contains("\"Opacity\": \"33\"") && json.contains("\"guiKey\": \"F8\"") && json.contains("\"theme\": \"Dark Purple\""), json);
        assertTrue(json.contains("\"clientVersion\": \"" + com.kindinject.client.Client.VERSION + "\""), json);

        // fresh client: load restores modules, settings, keybinds, GUI state
        ModuleManager b = modules();
        ClickGUIManager gb = new ClickGUIManager(b, Theme.load(), "1.8.9");
        ConfigManager cb = new ConfigManager(b, dir, ClientLogger.STDOUT);
        gb.attachConfig(cb);
        ConfigManager.Result res = cb.load();
        assertTrue(res.ok && res.problems.isEmpty(), res.toString());
        SettingsShowcaseModule sb = (SettingsShowcaseModule) b.get("Settings Showcase");
        assertTrue(b.get(demo.id()).isEnabled());
        assertEquals(Keys.A + 1, b.get(demo.id()).getKeyBind());
        assertEquals(33.0, sb.opacity.get(), 0.001);
        assertEquals("Compact", sb.layout.get());
        assertEquals(0x80123456, (int) sb.color.get());
        assertEquals(Keys.F1, (int) sb.actionKey.get());
        assertEquals(Category.RENDER, gb.gui().selected());
        assertEquals(Keys.F1 + 7, gb.guiKey());
        FakeHost hb = new FakeHost();
        gb.register(hb);
        open(gb, hb, r, 5_000_000_000L);
        assertEquals(gui.x(), gb.gui().x(), 1);
        assertEquals(gui.y(), gb.gui().y(), 1);

        // Reset: everything back to defaults
        cb.reset();
        assertFalse(b.get(demo.id()).isEnabled());
        assertEquals(80.0, sb.opacity.get(), 0.001);
        assertEquals(Keys.RIGHT_SHIFT, gb.guiKey());
        assertEquals(Category.COMBAT, gb.gui().selected());

        // Load brings the saved state back
        assertTrue(cb.load().ok);
        assertTrue(b.get(demo.id()).isEnabled());

        // corrupt file: kept aside, backup used, never throws
        cb.save(); // creates default.json.bak from the previous file
        Files.write(f.toPath(), "{ this is not json".getBytes(StandardCharsets.UTF_8));
        ConfigManager.Result rec = cb.load();
        assertTrue(rec.ok, rec.toString());
        assertTrue(rec.message.contains("backup"), rec.message);
        File[] corrupt = new File(dir, "config").listFiles((x, n) -> n.startsWith("default.json.corrupt-"));
        assertEquals(1, corrupt.length);

        // corrupt file and no backup: defaults, reported as failure
        new File(dir, "config/default.json.bak").delete();
        Files.write(f.toPath(), "[]".getBytes(StandardCharsets.UTF_8));
        ConfigManager.Result bad = cb.load();
        assertFalse(bad.ok);

        // named configs next to default.json; the last one used becomes the active one
        assertTrue(cb.save("default").ok);
        new File(dir, "config/default.json").setLastModified(System.currentTimeMillis() - 60_000);
        assertTrue(cb.save("pvp").ok);
        assertEquals("pvp", cb.active());
        assertTrue(new File(dir, "config/pvp.json").isFile());
        assertTrue(cb.list().contains("pvp") && cb.list().contains("default"), cb.list().toString());
        assertEquals("pvp", cb.list().get(0), "newest first");
        assertTrue(cb.load("!").ok);
        assertEquals("default", cb.active());
        assertTrue(cb.load("pvp").ok);
        assertFalse(cb.load("../evil").ok, "path names are refused");
        assertFalse(cb.load("missing").ok, "unknown config reported");
        assertEquals("pvp", cb.active());
        ConfigManager cc = new ConfigManager(modules(), dir, ClientLogger.STDOUT);
        assertTrue(cc.startup().ok);
        assertEquals("pvp", cc.active(), "startup loads the config used last");
    }

    @Test
    void configFromAnotherClientVersionIsReplaced(@TempDir File dir) throws Exception {
        ModuleManager a = modules();
        ConfigManager ca = new ConfigManager(a, dir, ClientLogger.STDOUT);
        Module demo = a.byCategory(Category.PLAYER).get(0);
        a.setEnabled(demo, true);
        demo.setKeyBind(Keys.A);
        assertTrue(ca.save().ok);
        File f = new File(dir, "config/default.json");
        String json = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8)
                .replace("\"clientVersion\": \"" + com.kindinject.client.Client.VERSION + "\"", "\"clientVersion\": \"0.2.0\"");
        Files.write(f.toPath(), json.getBytes(StandardCharsets.UTF_8));
        new File(dir, "config/default.json.bak").delete();

        ModuleManager b = modules();
        ConfigManager cb = new ConfigManager(b, dir, ClientLogger.STDOUT);
        ConfigManager.Result r = cb.startup();
        assertTrue(r.ok, r.toString());
        assertFalse(r.problems.isEmpty(), "replacement is reported");
        assertFalse(b.get(demo.id()).isEnabled(), "old state not applied");
        assertEquals(Keys.NONE, b.get(demo.id()).getKeyBind());
        assertTrue(new File(dir, "config/default.json.outdated-0.2.0").isFile(), "old file kept");
        String fresh = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
        assertTrue(fresh.contains(com.kindinject.client.Client.VERSION), "defaults saved with the current version");
        assertTrue(cb.load().ok && cb.load().problems.isEmpty(), "second load trusts the new file");

        // 0.2.0 layout: config/custom/<name>.json is moved up into config/
        File custom = new File(dir, "config/custom");
        custom.mkdirs();
        Files.write(new File(custom, "old.json").toPath(), fresh.getBytes(StandardCharsets.UTF_8));
        new ConfigManager(modules(), dir, ClientLogger.STDOUT).startup();
        assertTrue(new File(dir, "config/old.json").isFile());
        assertFalse(custom.exists());
    }

    private static Toasts.Toast last(ClickGUIManager m) {
        List<Toasts.Toast> l = m.toasts().active();
        return l.get(l.size() - 1);
    }

    @Test
    void closedGuiDrawsToastsOnHud() {
        ClickGUIManager m = new ClickGUIManager(modules(), Theme.load(), "1.8.9");
        FakeHost host = new FakeHost();
        m.register(host);
        m.toasts().post(Toasts.Kind.SUCCESS, "CLIENT", "Configuration saved.");
        FakeRenderer r = new FakeRenderer(480, 270, 2);
        m.renderHud(r, 1_000_000_000L);
        m.renderHud(r, 1_200_000_000L);
        assertTrue(r.strings.contains("Configuration saved."));
        m.renderHud(r, 9_000_000_000L);
        assertTrue(m.toasts().isEmpty(), "toasts disappear by themselves");
    }

    @Test
    void enabledModulesReceiveRealEventsOnly() {
        EventBus bus = new EventBus(null);
        ModuleManager mm = new ModuleManager(bus);
        DefaultModules.registerAll(mm, ClientLogger.STDOUT, "1.8.9");
        DemoModule.registerTestDemos(mm);
        DemoModule demo = (DemoModule) mm.byCategory(Category.COMBAT).get(0);
        bus.post(new TickEvent(1));
        assertEquals(0, demo.updates());
        mm.setEnabled(demo, true);
        bus.post(new TickEvent(2));
        bus.post(new TickEvent(3));
        assertEquals(2, demo.updates());
        FakeRenderer r = new FakeRenderer(480, 270, 2);
        Module watermark = mm.get("HUD Watermark");
        assertNotNull(watermark);
        mm.setEnabled(watermark, true);
        bus.post(new Render2DEvent(null, r));
        assertTrue(r.strings.contains("KindInject 1.8.9"));
    }

    @Test
    void legacyPropertiesRoundTrip(@TempDir File dir) throws Exception {
        ModuleManager a = modules();
        Module m = a.byCategory(Category.PLAYER).get(0);
        a.setEnabled(m, true);
        File f = new File(dir, "kindinject/modules.properties");
        a.save(f);
        ModuleManager b = modules();
        ConfigManager cb = new ConfigManager(b, new File(dir, "kindinject"), ClientLogger.STDOUT);
        ConfigManager.Result r = cb.migrateLegacy(f);
        assertNotNull(r);
        assertTrue(r.ok);
        assertTrue(b.get(m.id()).isEnabled());
    }
}
