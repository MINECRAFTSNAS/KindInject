package com.kindinject.injector.attach;

/** A classified failure: the stage it happened in, a user-facing reason and the hint to fix it. */
public class InjectionException extends Exception {
    private final InjectionStatus stage;
    private final String hint;

    public InjectionException(InjectionStatus stage, String message, String hint, Throwable cause) {
        super(message, cause);
        this.stage = stage;
        this.hint = hint;
    }

    public InjectionStatus stage() { return stage; }
    public String hint() { return hint; }
}
