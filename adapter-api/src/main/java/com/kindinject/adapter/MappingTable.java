package com.kindinject.adapter;

import org.objectweb.asm.Type;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Named (MCP / Mojang) to runtime (obfuscated) mapping table for one game version.
 * <p>
 * The table is never trusted blindly: {@link #verify(ClassLoader)} checks every entry against the
 * classes actually loaded in the game JVM (class present, member present with the exact runtime
 * descriptor). Tests cross-check the same table against the official mapping files.
 */
public final class MappingTable {

    public enum Kind { CLASS, METHOD, FIELD }

    public static final class Entry {
        public final Kind kind;
        public final String named;      // e.g. net/minecraft/client/Minecraft#tick
        public final String owner;      // runtime internal owner, e.g. gfj
        public final String name;       // runtime member name (class entries: same as owner)
        public final String desc;       // runtime descriptor (method/field), null for classes
        public final boolean isStatic;

        Entry(Kind kind, String named, String owner, String name, String desc, boolean isStatic) {
            this.kind = kind; this.named = named; this.owner = owner; this.name = name; this.desc = desc; this.isStatic = isStatic;
        }

        @Override public String toString() {
            return kind + " " + named + " -> " + owner + (kind == Kind.CLASS ? "" : "." + name + (desc == null ? "" : " " + desc));
        }
    }

    private final String namespace;
    private final Map<String, Entry> entries = new LinkedHashMap<String, Entry>();
    /** Entries the client can run without: a failed check disables what needs them instead of the whole injection. */
    private final java.util.Set<String> optional = new java.util.LinkedHashSet<String>();
    /** Entries that failed the last {@link #verify} run. */
    private final java.util.Set<String> unusable = new java.util.LinkedHashSet<String>();

    public MappingTable(String namespace) { this.namespace = namespace; }

    public String namespace() { return namespace; }

    public MappingTable cls(String named, String runtime) {
        put(new Entry(Kind.CLASS, named, runtime, runtime, null, false));
        return this;
    }

    public MappingTable method(String named, String owner, String name, String desc) {
        put(new Entry(Kind.METHOD, named, owner, name, desc, false));
        return this;
    }

    public MappingTable staticMethod(String named, String owner, String name, String desc) {
        put(new Entry(Kind.METHOD, named, owner, name, desc, true));
        return this;
    }

    public MappingTable field(String named, String owner, String name, String desc) {
        put(new Entry(Kind.FIELD, named, owner, name, desc, false));
        return this;
    }

    private void put(Entry e) {
        if (entries.containsKey(e.named)) throw new IllegalStateException("Duplicate mapping " + e.named);
        entries.put(e.named, e);
    }

    public Entry get(String named) {
        Entry e = entries.get(named);
        if (e == null) throw new HookException("No mapping for " + named + " in " + namespace);
        return e;
    }

    public boolean has(String named) { return entries.containsKey(named); }

    /** Marks entries as optional (see {@link #requiredProblems}). Unknown names are ignored. */
    public MappingTable optional(String... named) {
        for (String n : named) optional.add(n);
        return this;
    }

    public boolean isOptional(String named) { return optional.contains(named); }

    /** False when the entry failed the last {@link #verify} run (or is not in the table). */
    public boolean isUsable(String named) { return entries.containsKey(named) && !unusable.contains(named); }

    // ---- other runtime name sets (Forge SRG / Mojang names) ---------------------------------------

    /** Maps an obfuscated internal class name to its name in another runtime name set (null = unchanged). */
    public interface ClassNamer { String map(String obfInternal); }

    /** Runtime member name in another name set for one entry of this (obfuscated) table. */
    public interface MemberNamer { String map(Entry obfEntry, String namedMember); }

    /**
     * Builds the same table for another runtime name set. Used by tests and the generator to produce
     * the bundled overlay files; at runtime the overlay is read with {@link #overlay}.
     */
    public MappingTable remap(String newNamespace, ClassNamer classes, MemberNamer members) {
        MappingTable t = new MappingTable(newNamespace);
        t.optional.addAll(optional);
        for (Entry e : entries.values()) {
            String owner = mapClass(classes, e.owner);
            if (e.kind == Kind.CLASS) { t.put(new Entry(Kind.CLASS, e.named, owner, owner, null, false)); continue; }
            String member = e.named.substring(e.named.indexOf('#') + 1);
            String name = "<init>".equals(e.name) ? "<init>" : members.map(e, member);
            if (name == null) throw new HookException("No runtime name for " + e + " in " + newNamespace);
            t.put(new Entry(e.kind, e.named, owner, name, remapDesc(e.desc, classes), e.isStatic));
        }
        return t;
    }

    private static final Pattern OBJ = Pattern.compile("L([^;]+);");

    static String mapClass(ClassNamer classes, String internal) {
        String m = classes.map(internal);
        return m == null ? internal : m;
    }

    public static String remapDesc(String desc, ClassNamer classes) {
        if (desc == null) return null;
        Matcher m = OBJ.matcher(desc);
        StringBuffer sb = new StringBuffer();
        while (m.find()) m.appendReplacement(sb, Matcher.quoteReplacement("L" + mapClass(classes, m.group(1)) + ";"));
        m.appendTail(sb);
        return sb.toString();
    }

    /** One line per entry: {@code named<TAB>owner<TAB>name<TAB>desc}. */
    public String toOverlay() {
        StringBuilder sb = new StringBuilder("# KindInject runtime names: ").append(namespace).append('\n');
        for (Entry e : entries.values()) {
            sb.append(e.named).append('\t').append(e.owner).append('\t').append(e.name).append('\t')
                    .append(e.desc == null ? "-" : e.desc).append('\n');
        }
        return sb.toString();
    }

    /**
     * Reads an overlay written by {@link #toOverlay} on top of {@code base}: kinds and static flags
     * come from the base table, owner/name/descriptor from the overlay. Every base entry must be present.
     */
    public static MappingTable overlay(MappingTable base, String namespace, Reader in) throws IOException {
        Map<String, String[]> rows = new LinkedHashMap<String, String[]>();
        BufferedReader r = new BufferedReader(in);
        String line;
        while ((line = r.readLine()) != null) {
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] p = line.split("\t");
            if (p.length == 4) rows.put(p[0], p);
        }
        MappingTable t = new MappingTable(namespace);
        t.optional.addAll(base.optional);
        for (Entry e : base.entries.values()) {
            String[] p = rows.get(e.named);
            if (p == null && base.optional.contains(e.named)) { t.put(e); continue; } // fails verify, so it is skipped
            if (p == null) throw new HookException("Runtime name overlay " + namespace + " has no entry for " + e.named);
            t.put(new Entry(e.kind, e.named, p[1], p[2], "-".equals(p[3]) ? null : p[3], e.isStatic));
        }
        return t;
    }

    /** {@link #overlay} from a classpath resource next to {@code anchor}. */
    public static MappingTable overlayResource(MappingTable base, String namespace, Class<?> anchor, String resource) {
        InputStream in = anchor.getResourceAsStream(resource);
        if (in == null) throw new HookException("Missing runtime name overlay " + resource);
        try {
            try {
                return overlay(base, namespace, new InputStreamReader(in, "UTF-8"));
            } finally {
                in.close();
            }
        } catch (IOException e) {
            throw new HookException("Could not read " + resource + ": " + e);
        }
    }

    /** Adds one extra entry (loader-specific classes such as Forge's GuiIngameForge). */
    public MappingTable extraMethod(String named, String owner, String name, String desc) { return method(named, owner, name, desc); }

    /** Runtime internal class name for a named class. */
    public String c(String named) { return get(named).owner; }

    /** Runtime binary (dotted) class name. */
    public String binary(String named) { return c(named).replace('/', '.'); }

    public List<Entry> all() { return Collections.unmodifiableList(new ArrayList<Entry>(entries.values())); }

    /**
     * Resolves every entry against the game class loader.
     * @return list of problems; empty when every mapping matches the running game
     */
    public List<String> verify(ClassLoader gameLoader) {
        List<String> problems = new ArrayList<String>();
        unusable.clear();
        for (Entry e : entries.values()) {
            String p = check(e, gameLoader);
            if (p != null) { problems.add(p); unusable.add(e.named); }
        }
        return problems;
    }

    /**
     * Like {@link #verify} (and updates {@link #isUsable} the same way), but returns only the problems of
     * required entries. Optional entries that fail are listed in {@code skipped} when it is not null.
     */
    public List<String> requiredProblems(ClassLoader gameLoader, List<String> skipped) {
        List<String> required = new ArrayList<String>();
        unusable.clear();
        for (Entry e : entries.values()) {
            String p = check(e, gameLoader);
            if (p == null) continue;
            unusable.add(e.named);
            if (optional.contains(e.named)) { if (skipped != null) skipped.add(p); }
            else required.add(p);
        }
        return required;
    }

    private static String check(Entry e, ClassLoader gameLoader) {
        try {
            Class<?> owner = Class.forName(e.owner.replace('/', '.'), false, gameLoader);
            if (e.kind == Kind.METHOD && "<init>".equals(e.name)) {
                if (findConstructor(owner, e.desc) == null) return "missing " + e;
            } else if (e.kind == Kind.METHOD) {
                if (findMethod(owner, e.name, e.desc, e.isStatic) == null) return "missing " + e;
            } else if (e.kind == Kind.FIELD) {
                if (findField(owner, e.name, e.desc) == null) return "missing " + e;
            }
            return null;
        } catch (ClassNotFoundException ex) {
            return "class not loadable " + e;
        } catch (LinkageError ex) {
            return "linkage error " + e + ": " + ex;
        }
    }

    /** Finds a method declared on {@code owner} or a superclass with the exact runtime descriptor. */
    public static Method findMethod(Class<?> owner, String name, String desc, boolean isStatic) {
        for (Class<?> c = owner; c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (m.getName().equals(name) && Type.getMethodDescriptor(m).equals(desc)
                        && Modifier.isStatic(m.getModifiers()) == isStatic) {
                    m.setAccessible(true);
                    return m;
                }
            }
        }
        return null;
    }

    public static Constructor<?> findConstructor(Class<?> owner, String desc) {
        for (Constructor<?> k : owner.getDeclaredConstructors()) {
            if (Type.getConstructorDescriptor(k).equals(desc)) { k.setAccessible(true); return k; }
        }
        return null;
    }

    public static Field findField(Class<?> owner, String name, String desc) {
        for (Class<?> c = owner; c != null; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (f.getName().equals(name) && Type.getDescriptor(f.getType()).equals(desc)) {
                    f.setAccessible(true);
                    return f;
                }
            }
        }
        return null;
    }

    /**
     * The class whose code really runs for method {@code named} on {@code instance}: the most derived
     * class from {@code instance.getClass()} up that declares the method (same name and descriptor).
     * Forge replaces vanilla HUD classes with subclasses (GuiIngameForge on 1.8.9) whose override
     * does not call super, so a hook on the vanilla method would never run there.
     * @return runtime internal class name, the mapped owner when nothing overrides it
     */
    public String effectiveOwner(String named, Object instance) {
        Entry e = get(named);
        if (instance == null) return e.owner;
        for (Class<?> c = instance.getClass(); c != null; c = c.getSuperclass()) {
            String internal = c.getName().replace('.', '/');
            if (internal.equals(e.owner)) return e.owner;
            try {
                for (Method m : c.getDeclaredMethods()) {
                    if (m.getName().equals(e.name) && Type.getMethodDescriptor(m).equals(e.desc) && !Modifier.isStatic(m.getModifiers())) return internal;
                }
            } catch (Throwable ignored) {
                // class not linkable: keep looking up
            }
        }
        return e.owner;
    }

    /** Resolves a mapped method on the live class or throws a descriptive {@link HookException}. */
    public Method resolveMethod(ClassLoader gameLoader, String named) {
        Entry e = get(named);
        Method m = findMethod(Reflect.cls(gameLoader, e.owner.replace('/', '.')), e.name, e.desc, e.isStatic);
        if (m == null) throw new HookException("Mapping did not resolve: " + e);
        return m;
    }

    public Field resolveField(ClassLoader gameLoader, String named) {
        Entry e = get(named);
        Field f = findField(Reflect.cls(gameLoader, e.owner.replace('/', '.')), e.name, e.desc);
        if (f == null) throw new HookException("Mapping did not resolve: " + e);
        return f;
    }

    public Class<?> resolveClass(ClassLoader gameLoader, String named) {
        return Reflect.cls(gameLoader, binary(named));
    }
}
