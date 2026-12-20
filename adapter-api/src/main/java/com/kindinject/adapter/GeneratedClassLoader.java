package com.kindinject.adapter;

/**
 * Child of the game's class loader used to define generated subclasses of Minecraft screens.
 * Classes under com.kindinject are resolved from the agent's loader so generated code can call
 * the hook bridge even when the game runs in a custom class loader.
 */
public final class GeneratedClassLoader extends ClassLoader {
    private final ClassLoader agentLoader;

    public GeneratedClassLoader(ClassLoader gameLoader, ClassLoader agentLoader) {
        super(gameLoader);
        this.agentLoader = agentLoader;
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        if (name.startsWith("com.kindinject.")) {
            return Class.forName(name, false, agentLoader);
        }
        return super.loadClass(name, resolve);
    }

    public Class<?> define(String binaryName, byte[] bytes) {
        return defineClass(binaryName, bytes, 0, bytes.length);
    }
}
