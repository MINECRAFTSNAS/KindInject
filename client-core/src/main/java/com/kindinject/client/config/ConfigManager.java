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
 * &lt;gameDir&gt;/kindinject/config/&lt;name&gt;.json   (default.json is the "default" config)
 * &lt;gameDir&gt;/kindinject/config/last.txt        (name of the config loaded last)
 * </pre>
 * Every file records the client version that wrote it. A file from another client version is
 * not trusted: it is kept as {@code <name>.json.outdated-<version>} and replaced by defaults.
 * Every failure is reported in the returned {@link Result}; nothing here throws into the game. A
 * file that cannot be parsed is kept as {@code *.corrupt-<time>} and the last good backup is used.
 */
public final class ConfigManager {

    public static final int FORMAT = 2;
    public static final String DEFAULT = "default";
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
    private volatile String active = DEFAULT;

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
    public File defaultFile() { return file(DEFAULT); }

    /** Name of the config that save() / load() without a name use (the one loaded or saved last). */
    public String active() { return active; }

    /**
     * File of a named config. "default" and "!" mean default.json. Only letters, digits, '_', '-'
     * and '.' are allowed, so a name can never point outside the config folder.
     */
    public File file(String name) { return new File(dir, normalize(name) + ".json"); }

    static String normalize(String name) {
        String n = name == null ? "" : name.trim();
        if (n.toLowerCase(java.util.Locale.ROOT).endsWith(".json")) n = n.substring(0, n.length() - 5);
        if (n.isEmpty() || n.equals("!")) return DEFAULT;
        if (!n.matches("[A-Za-z0-9_.-]+") || n.startsWith(".")) throw new IllegalArgumentException("Bad config name '" + name + "'");
        return n;
    }

    /** Saved configs, newest first. */
    public List<String> list() {
        File[] files = dir.listFiles();
        List<File> found = new ArrayList<File>();
        if (files != null) for (File f : files) if (f.isFile() && f.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".json")) found.add(f);
        Collections.sort(found, new java.util.Comparator<File>() {
            public int compare(File a, File b) {
                int c = Long.compare(b.lastModified(), a.lastModified());
                return c != 0 ? c : a.getName().compareTo(b.getName());
            }
        });
        List<String> out = new ArrayList<String>();
        for (File f : found) out.add(f.getName().substring(0, f.getName().length() - 5));
        return out;
    }

    private File lastFile() { return new File(dir, "last.txt"); }

    private void setActive(String name) {
        active = name;
        try {
            if (!dir.isDirectory() && !dir.mkdirs()) return;
            OutputStream out = new FileOutputStream(lastFile());
            try { out.write(name.getBytes(UTF8)); } finally { out.close(); }
        } catch (IOException e) {
            log.warn("Cannot remember last config: " + e.getMessage());
        }
    }

    /**
     * Startup: moves 0.2.0 configs from config/custom/ up into config/, then loads the config that
     * was used last (default when none).
     */
    public Result startup() {
        File custom = new File(dir, "custom");
        File[] old = custom.listFiles();
        if (old != null) {
            for (File f : old) {
                File to = new File(dir, f.getName());
                if (f.isFile() && !to.exists() && !f.renameTo(to)) log.warn("Cannot move " + f + " to " + to);
            }
            String[] left = custom.list();
            if (left != null && left.length == 0) custom.delete();
        }
        String last = DEFAULT;
        try {
            if (lastFile().isFile()) last = normalize(read(lastFile()).trim());
        } catch (Throwable t) {
            log.warn("Ignoring last.txt: " + t.getMessage());
        }
        if (!file(last).isFile() && !new File(file(last).getPath() + ".bak").isFile()) last = DEFAULT;
        return load(last);
    }

    // ---- snapshot ---------------------------------------------------------------------------

    public Map<String, Object> snapshot() {
        Map<String, Object> root = new LinkedHashMap<String, Object>();
        root.put("format", FORMAT);
        root.put("clientVersion", com.kindinject.client.Client.VERSION);
        Map<String, Object> mods = new LinkedHashMap<String, Object>();
        for (Module m : modules.all()) {
            Map<String, Object> e = new LinkedHashMap<String, Object>();
            e.put("enabled", m.isEnabled());
            e.put("key", Keys.name(m.getKeyBind()));
            e.put("hidden", m.isHidden());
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
            if (e.containsKey("hidden")) m.setHidden(Json.bool(e, "hidden", m.isDefaultHidden()));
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

    /** Saves the active config. */
    public Result save() { return saveTo(file(active)); }

    /** Saves under a name and makes it the active config. */
    public Result save(String name) {
        String n;
        try { n = normalize(name); } catch (IllegalArgumentException e) { return fail(e.getMessage()); }
        Result r = saveTo(file(n));
        if (r.ok) setActive(n);
        return r;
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

    /** Loads the active config again. */
    public Result load() { return load(active); }

    /** Loads a named config and makes it the active one. A missing config is reported, defaults stay. */
    public Result load(String name) {
        String n;
        try { n = normalize(name); } catch (IllegalArgumentException e) { return fail(e.getMessage()); }
        File f = file(n);
        if (!f.isFile() && !new File(f.getPath() + ".bak").isFile() && !n.equals(DEFAULT)) {
            return fail("Config '" + n + "' not found");
        }
        Result r = loadFrom(f);
        if (r.ok) setActive(n);
        return r;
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
        Result outdated = replaceIfOutdated(file, root);
        if (outdated != null) return outdated;
        List<String> problems = apply(root);
        return new Result(true, problems.isEmpty() ? "Configuration loaded" : "Configuration loaded with " + problems.size() + " problem(s)", problems);
    }

    private Result loadBackup(File file, File bak, String why) {
        try {
            Map<String, Object> root = Json.obj(Json.parse(read(bak)));
            if (!com.kindinject.client.Client.VERSION.equals(Json.str(root, "clientVersion", null))) {
                reset();
                return new Result(true, "Config " + why + " and its backup is from another client version; using defaults", Collections.<String>emptyList());
            }
            List<String> problems = apply(root);
            return new Result(true, "Config " + why + "; restored the last backup", problems);
        } catch (Throwable t) {
            return fail("Config " + why + " and its backup is unreadable; using defaults");
        }
    }

    /**
     * A config written by another client version is not trusted: module ids, settings and defaults
     * may have changed. It is kept as name.json.outdated-version, defaults are applied and saved.
     * @return null when the file is from this version
     */
    private Result replaceIfOutdated(File file, Map<String, Object> root) {
        String v = Json.str(root, "clientVersion", null);
        String current = com.kindinject.client.Client.VERSION;
        if (current.equals(v)) return null;
        String from = v == null ? "0.2.0 or older" : v;
        File kept = new File(file.getPath() + ".outdated-" + (v == null ? "old" : v.replaceAll("[^A-Za-z0-9_.-]", "_")));
        if (kept.exists()) kept.delete();
        boolean moved = file.renameTo(kept);
        File bak = new File(file.getPath() + ".bak");
        if (bak.isFile()) bak.delete();
        reset();
        Result saved = saveTo(file);
        String msg = "Config " + file.getName() + " was written by client " + from + ", not " + current
                + "; replaced with defaults" + (moved ? " (old file kept as " + kept.getName() + ")" : "");
        log.warn(msg);
        List<String> p = new ArrayList<String>();
        p.add(msg);
        if (!saved.ok) p.add(saved.message);
        return new Result(true, "Old config replaced with defaults", p);
    }

    /** Disables every module, restores every setting and keybind, resets all sections. */
    public Result reset() {
        for (Module m : modules.all()) {
            modules.setEnabled(m, false);
            m.setKeyBind(Keys.NONE);
            m.setHidden(m.isDefaultHidden());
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
