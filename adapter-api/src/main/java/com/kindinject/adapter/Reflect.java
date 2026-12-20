package com.kindinject.adapter;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Small reflection helpers that fail with descriptive messages. */
public final class Reflect {
    private Reflect() {}

    public static Class<?> cls(ClassLoader cl, String binaryName) {
        try {
            return Class.forName(binaryName, false, cl);
        } catch (ClassNotFoundException e) {
            throw new HookException("Class not found in game class loader: " + binaryName, e);
        }
    }

    public static Field field(Class<?> owner, String name, Class<?> type) {
        for (Class<?> c = owner; c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                if (type != null && !type.isAssignableFrom(f.getType()) && f.getType() != type) {
                    throw new HookException("Field " + owner.getName() + "." + name + " has type " + f.getType().getName() + ", expected " + type.getName());
                }
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignored) {
                // continue with superclass
            }
        }
        throw new HookException("Field not found: " + owner.getName() + "." + name);
    }

    public static Method method(Class<?> owner, String name, Class<?>... params) {
        for (Class<?> c = owner; c != null; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod(name, params);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException ignored) {
                // continue with superclass
            }
        }
        StringBuilder sb = new StringBuilder();
        for (Class<?> p : params) sb.append(p.getName()).append(',');
        throw new HookException("Method not found: " + owner.getName() + "." + name + "(" + sb + ")");
    }

    public static Object get(Field f, Object target) {
        try { return f.get(target); } catch (IllegalAccessException e) { throw new HookException("Cannot read " + f, e); }
    }

    public static int getInt(Field f, Object target) {
        try { return f.getInt(target); } catch (IllegalAccessException e) { throw new HookException("Cannot read " + f, e); }
    }

    public static Object call(Method m, Object target, Object... args) {
        try {
            return m.invoke(target, args);
        } catch (java.lang.reflect.InvocationTargetException e) {
            Throwable c = e.getCause();
            if (c instanceof RuntimeException) throw (RuntimeException) c;
            if (c instanceof Error) throw (Error) c;
            throw new HookException("Call failed: " + m, c);
        } catch (IllegalAccessException e) {
            throw new HookException("Cannot call " + m, e);
        }
    }
}
