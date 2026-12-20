package com.kindinject.adapter;

/** A single, version specific bytecode hook into one exactly identified method. */
public interface GameHook {

    /** Short id, e.g. "tick". */
    String id();

    /** Internal (slash separated) runtime class name. */
    String getTargetClass();

    String getTargetMethod();

    String getTargetDescriptor();

    /** Checks the hook definition itself (non-empty names, well-formed descriptor). */
    boolean validate();

    /**
     * Returns transformed bytes.
     * @throws HookException when the exact method (name + descriptor) is missing or ambiguous
     */
    byte[] transform(byte[] originalBytes);
}
