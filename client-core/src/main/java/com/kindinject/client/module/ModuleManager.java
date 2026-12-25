package com.kindinject.client.module;

import com.kindinject.client.EventBus;
import com.kindinject.client.event.EventListener;
import com.kindinject.client.event.Render2DEvent;
import com.kindinject.client.event.Render3DEvent;
import com.kindinject.client.event.TickEvent;
import com.kindinject.client.settings.Setting;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.CopyOnWriteArrayList;

/** Registration, lookup, lifecycle, event wiring and persistence of modules. */
public final class ModuleManager {

    public interface Listener {
        void onToggle(Module module, boolean enabled);
        void onError(Module module, String phase, Throwable error);
    }

    private final Map<String, Module> modules = new LinkedHashMap<String, Module>();
    private final EventBus bus;
    private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<Listener>();

    private final EventListener<TickEvent> tick = new EventListener<TickEvent>() {
        public void on(TickEvent e) {
            for (Module m : enabledModules()) {
                try { m.onUpdate(); } catch (Throwable t) { error(m, "onUpdate", t); }
            }
        }
    };
    private final EventListener<Render2DEvent> render2d = new EventListener<Render2DEvent>() {
        public void on(Render2DEvent e) {
            for (Module m : enabledModules()) {
                try { m.onRender2D(e.renderer()); } catch (Throwable t) { error(m, "onRender2D", t); }
            }
        }
    };
    private final EventListener<Render3DEvent> render3d = new EventListener<Render3DEvent>() {
        public void on(Render3DEvent e) {
            for (Module m : enabledModules()) {
                try { m.onRender3D(); } catch (Throwable t) { error(m, "onRender3D", t); }
            }
        }
    };

    public ModuleManager(EventBus bus) {
        this.bus = bus;
        bus.subscribe(TickEvent.class, tick);
        bus.subscribe(Render2DEvent.class, render2d);
        bus.subscribe(Render3DEvent.class, render3d);
    }

    public void addListener(Listener l) { listeners.add(l); }

    public synchronized void register(Module m) {
        String id = m.id();
        if (modules.containsKey(id)) throw new IllegalStateException("Duplicate module " + id);
        modules.put(id, m);
    }

    public synchronized List<Module> all() { return Collections.unmodifiableList(new ArrayList<Module>(modules.values())); }

    public synchronized Module get(String nameOrId) {
        Module m = modules.get(nameOrId);
        if (m != null) return m;
        for (Module x : modules.values()) if (x.getName().equalsIgnoreCase(nameOrId)) return x;
        return null;
    }

    public synchronized List<Module> byCategory(Category c) {
        List<Module> out = new ArrayList<Module>();
        for (Module m : modules.values()) if (m.getCategory() == c) out.add(m);
        return out;
    }

    public synchronized List<Module> enabledModules() {
        List<Module> out = new ArrayList<Module>();
        for (Module m : modules.values()) if (m.isEnabled()) out.add(m);
        return out;
    }

    /** Turns the module off and keeps it off: setEnabled(m, true) is ignored from now on (config, keys, GUI, commands). */
    public void markUnavailable(Module m, String reason) {
        setEnabled(m, false);
        m.setUnavailableInternal(reason == null ? "Not available in this game" : reason);
    }

    public void setEnabled(Module m, boolean enabled) {
        if (enabled && !m.isAvailable()) return;
        if (m.isEnabled() == enabled) return;
        try {
            if (enabled) m.onEnable(); else m.onDisable();
        } catch (Throwable t) {
            error(m, enabled ? "onEnable" : "onDisable", t);
            if (enabled) return; // stay disabled when enabling failed
        }
        m.setEnabledInternal(enabled);
        for (Listener l : listeners) {
            try { l.onToggle(m, enabled); } catch (Throwable ignored) { /* listener issues are not module issues */ }
        }
    }

    public void toggle(Module m) { setEnabled(m, !m.isEnabled()); }

    /** Disables every module (calls onDisable) and detaches from the bus. */
    public void shutdown() {
        for (Module m : enabledModules()) setEnabled(m, false);
        bus.unsubscribe(TickEvent.class, tick);
        bus.unsubscribe(Render2DEvent.class, render2d);
        bus.unsubscribe(Render3DEvent.class, render3d);
    }

    private void error(Module m, String phase, Throwable t) {
        for (Listener l : listeners) {
            try { l.onError(m, phase, t); } catch (Throwable ignored) { /* nothing more to do */ }
        }
    }

    // ---- config ----------------------------------------------------------------------------

    public void save(File file) throws IOException {
        Properties p = new Properties();
        for (Module m : all()) {
            p.setProperty(m.id() + ".enabled", String.valueOf(m.isEnabled()));
            p.setProperty(m.id() + ".key", String.valueOf(m.getKeyBind()));
            for (Setting<?> s : m.getSettings()) p.setProperty(m.id() + ".setting." + s.name(), s.serialize());
        }
        File parent = file.getAbsoluteFile().getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) throw new IOException("Cannot create " + parent);
        File tmp = new File(file.getPath() + ".tmp");
        OutputStream out = new FileOutputStream(tmp);
        try { p.store(out, "KindInject module config"); } finally { out.close(); }
        if (file.exists() && !file.delete()) throw new IOException("Cannot replace " + file);
        if (!tmp.renameTo(file)) throw new IOException("Cannot move " + tmp + " to " + file);
    }

    /** @return list of problems found (unknown values are skipped, never fatal) */
    public List<String> load(File file) throws IOException {
        List<String> problems = new ArrayList<String>();
        if (!file.isFile()) return problems;
        Properties p = new Properties();
        InputStream in = new FileInputStream(file);
        try { p.load(in); } finally { in.close(); }
        for (Module m : all()) {
            String key = p.getProperty(m.id() + ".key");
            if (key != null) {
                try { m.setKeyBind(Integer.parseInt(key)); } catch (NumberFormatException e) { problems.add("bad key for " + m.id()); }
            }
            for (Setting<?> s : m.getSettings()) {
                String v = p.getProperty(m.id() + ".setting." + s.name());
                if (v != null && !s.deserialize(v)) problems.add("bad value '" + v + "' for " + m.id() + "." + s.name());
            }
            String en = p.getProperty(m.id() + ".enabled");
            if ("true".equals(en)) setEnabled(m, true);
        }
        return problems;
    }
}
