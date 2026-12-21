package com.kindinject.client.config;

import com.kindinject.client.ClientLogger;
import com.kindinject.client.input.Keys;
import com.kindinject.client.module.Module;
import com.kindinject.client.module.ModuleManager;
import com.kindinject.client.settings.Setting;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * JSON configuration on top of the existing {@link ModuleManager}: module state, settings and
 * keybinds, plus named sections contributed by other parts of the client (the ClickGUI stores its
 * theme, position, size and last category through a {@link Section}).
 * <pre>
 * &lt;gameDir&gt;/kindinject/config/default.json
 * &lt;gameDir&gt;/kindinject/config/custom/&lt;name&gt;.json
 * </pre>
 * Every failure is reported in the returned {@link Result}; nothing here throws into the game. A
 * file that cannot be parsed is kept as {@code *.corrupt-<time>} and the last good backup is used.
 */
public final class ConfigManager {

    public static final int FORMAT = 1;
    private static final Charset UTF8 = Charset.forName("UTF-8");

    /** A named part of the config owned by another component. */
    public interface Section {
        String name();
        Map<String, Object> save();
        void load(Map<String, Object> data);
        void reset();
    }

    public static final class Result {
        public final boolean ok;
        public final String message;
        public final List<String> problems;

        Result(boolean ok, String message, List<String> problems) {
            this.ok = ok;
            this.message = message;
            this.problems = Collections.unmodifiableList(problems);
        }

        @Override public String toString() { return (ok ? "OK: " : "FAILED: ") + message + (problems.isEmpty() ? "" : " " + problems); }
    }

    private final ModuleManager modules;
    private final ClientLogger log;
    private final File dir;
    private final CopyOnWriteArrayList<Section> sections = new CopyOnWriteArrayList<Section>();

    public ConfigManager(ModuleManager modules, File dataDir, ClientLogger log) {
        this.modules = modules;
        this.log = log;
        this.dir = new File(dataDir, "config");
        // load the JSON classes now: the save in the JVM shutdown hook must not depend on the
        // agent jar still being readable at exit
        Json.write(new LinkedHashMap<String, Object>());
        try { Json.parse("{}"); } catch (Json.ParseException ignored) { }
    }

    public void addSection(Section s) { sections.add(s); }

    public File directory() { return dir; }
    public File defaultFile() { return new File(dir, "default.json"); }
    public File customDir() { return new File(dir, "custom"); }

    public File customFile(String name) {
        String safe = name == null ? "" : name.replaceAll("[^A-Za-z0-9_.-]", "_");
        if (safe.isEmpty() || safe.startsWith(".")) throw new IllegalArgumentException("Bad config name '" + name + "'");
        return new File(customDir(), safe.endsWith(".json") ? safe : safe + ".json");
    }

    /** Names of saved custom configs, sorted. */
    public List<String> customConfigs() {
        String[] files = customDir().list();
        List<String> out = new ArrayList<String>();
        if (files == null) return out;
        Arrays.sort(files);
        for (String f : files) if (f.endsWith(".json")) out.add(f.substring(0, f.length() - 5));
        return out;
    }

    // ---- snapshot ---------------------------------------------------------------------------

    public Map<String, Object> snapshot() {
        Map<String, Object> root = new LinkedHashMap<String, Object>();
        root.put("format", FORMAT);
        Map<String, Object> mods = new LinkedHashMap<String, Object>();
        for (Module m : modules.all()) {
            Map<String, Object> e = new LinkedHashMap<String, Object>();
            e.put("enabled", m.isEnabled());
            e.put("key", Keys.name(m.getKeyBind()));
            Map<String, Object> st = new LinkedHashMap<String, Object>();
            for (Setting<?> s : m.getSettings()) st.put(s.name(), s.serialize());
            e.put("settings", st);
            mods.put(m.id(), e);
        }
        root.put("modules", mods);
        for (Section s : sections) {
            try {
                root.put(s.name(), s.save());
            } catch (Throwable t) {
                log.warn("Config section '" + s.name() + "' could not be saved: " + t);
            }
        }
        return root;
    }

    /** Applies a parsed config. Unknown modules / bad values are skipped and reported. */
    public List<String> apply(Map<String, Object> root) {
        List<String> problems = new ArrayList<String>();
        Map<String, Object> mods = Json.obj(root.get("modules"));
        for (Module m : modules.all()) {
            if (!mods.containsKey(m.id())) continue;
            Map<String, Object> e = Json.obj(mods.get(m.id()));
            String key = Json.str(e, "key", null);
            if (key != null) {
                int k = Keys.parse(key);
                if (k == Keys.NONE && !"NONE".equalsIgnoreCase(key)) problems.add("bad key '" + key + "' for " + m.id());
                else m.setKeyBind(k);
            }
            Map<String, Object> st = Json.obj(e.get("settings"));
            for (Setting<?> s : m.getSettings()) {
                Object v = st.get(s.name());
                if (v != null && !s.deserialize(String.valueOf(v))) problems.add("bad value '" + v + "' for " + m.id() + "." + s.name());
            }
            if (e.containsKey("enabled")) modules.setEnabled(m, Json.bool(e, "enabled", false));
        }
        for (Section s : sections) {
            if (!root.containsKey(s.name())) continue;
            try {
                s.load(Json.obj(root.get(s.name())));
            } catch (Throwable t) {
                problems.add("section '" + s.name() + "': " + t);
            }
        }
        return problems;
    }

    // ---- file operations --------------------------------------------------------------------

    public Result save() { return saveTo(defaultFile()); }

    public Result saveCustom(String name) {
        try { return saveTo(customFile(name)); } catch (IllegalArgumentException e) { return fail(e.getMessage()); }
    }

    public Result saveTo(File file) {
        try {
            String text = Json.write(snapshot());
            File parent = file.getAbsoluteFile().getParentFile();
            if (parent != null && !parent.isDirectory() && !parent.mkdirs()) throw new IOException("Cannot create " + parent);
            File tmp = new File(file.getPath() + ".tmp");
            OutputStream out = new FileOutputStream(tmp);
            try { out.write(text.getBytes(UTF8)); } finally { out.close(); }
            if (file.isFile()) {
                File bak = new File(file.getPath() + ".bak");
                if (bak.exists() && !bak.delete()) log.warn("Cannot delete old backup " + bak);
                if (!file.renameTo(bak)) log.warn("Cannot back up " + file);
            }
            if (!tmp.renameTo(file)) throw new IOException("Cannot move " + tmp + " to " + file);
            return new Result(true, "Configuration saved (" + file.getName() + ")", Collections.<String>emptyList());
        } catch (Throwable t) {
            log.error("Config save failed: " + file, t);
            return fail("Save failed: " + t.getMessage());
        }
    }

    public Result load() { return loadFrom(defaultFile()); }

    public Result loadCustom(String name) {
        try { return loadFrom(customFile(name)); } catch (IllegalArgumentException e) { return fail(e.getMessage()); }
    }

    /**
     * Loads a config file. A file that does not exist is not an error (defaults stay). A file
     * that cannot be read or parsed is renamed to *.corrupt-time and its .bak is tried instead.
     */
    public Result loadFrom(File file) {
        if (!file.isFile()) {
            File bak = new File(file.getPath() + ".bak");
            if (bak.isFile()) return loadBackup(file, bak, "missing");
            return new Result(true, "No saved configuration yet; using defaults", Collections.<String>emptyList());
        }
        Map<String, Object> root;
        try {
            root = Json.obj(Json.parse(read(file)));
            if (!root.containsKey("modules")) throw new Json.ParseException("not a KindInject config (no 'modules')");
        } catch (Throwable t) {
            File corrupt = new File(file.getPath() + ".corrupt-" + new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date()));
            boolean moved = file.renameTo(corrupt);
            log.warn("Config " + file + " is unreadable (" + t.getMessage() + ")" + (moved ? ", kept as " + corrupt.getName() : ""));
            File bak = new File(file.getPath() + ".bak");
            if (bak.isFile()) return loadBackup(file, bak, "unreadable");
            return fail("Config was unreadable and has been reset to defaults");
        }
        List<String> problems = apply(root);
        return new Result(true, problems.isEmpty() ? "Configuration loaded" : "Configuration loaded with " + problems.size() + " problem(s)", problems);
    }

    private Result loadBackup(File file, File bak, String why) {
        try {
            Map<String, Object> root = Json.obj(Json.parse(read(bak)));
            List<String> problems = apply(root);
            return new Result(true, "Config " + why + "; restored the last backup", problems);
        } catch (Throwable t) {
            return fail("Config " + why + " and its backup is unreadable; using defaults");
        }
    }

    /** Disables every module, restores every setting and keybind, resets all sections. */
    public Result reset() {
        for (Module m : modules.all()) {
            modules.setEnabled(m, false);
            m.setKeyBind(Keys.NONE);
            for (Setting<?> s : m.getSettings()) s.reset();
        }
        for (Section s : sections) {
            try { s.reset(); } catch (Throwable t) { log.warn("Config section '" + s.name() + "' reset failed: " + t); }
        }
        return new Result(true, "Configuration reset to defaults", Collections.<String>emptyList());
    }

    /** One-time import of the 0.1.0 modules.properties when no JSON config exists yet. */
    public Result migrateLegacy(File legacyProperties) {
        if (defaultFile().isFile() || !legacyProperties.isFile()) return null;
        try {
            List<String> p = modules.load(legacyProperties);
            return new Result(true, "Imported legacy " + legacyProperties.getName(), p);
        } catch (IOException e) {
            return fail("Legacy config import failed: " + e.getMessage());
        }
    }

    private Result fail(String msg) { return new Result(false, msg, Collections.<String>emptyList()); }

    private static String read(File f) throws IOException {
        InputStream in = new FileInputStream(f);
        try {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) o.write(b, 0, n);
            return new String(o.toByteArray(), UTF8);
        } finally {
            in.close();
        }
    }
}
