package com.kindinject.adapter;

import org.objectweb.asm.Type;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
        for (Entry e : entries.values()) {
            try {
                Class<?> owner = Class.forName(e.owner.replace('/', '.'), false, gameLoader);
                if (e.kind == Kind.METHOD && "<init>".equals(e.name)) {
                    if (findConstructor(owner, e.desc) == null) problems.add("missing " + e);
                } else if (e.kind == Kind.METHOD) {
                    if (findMethod(owner, e.name, e.desc, e.isStatic) == null) problems.add("missing " + e);
                } else if (e.kind == Kind.FIELD) {
                    if (findField(owner, e.name, e.desc) == null) problems.add("missing " + e);
                }
            } catch (ClassNotFoundException ex) {
                problems.add("class not loadable " + e);
            } catch (LinkageError ex) {
                problems.add("linkage error " + e + ": " + ex);
            }
        }
        return problems;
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
