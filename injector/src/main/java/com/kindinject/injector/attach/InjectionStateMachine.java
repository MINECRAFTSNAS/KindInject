package com.kindinject.injector.attach;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/** Allowed status transitions. Any non-idle state may fail; READY/FAILED only restart via IDLE/SCANNING/TARGET_SELECTED. */
public final class InjectionStateMachine {
    private static final Map<InjectionStatus, Set<InjectionStatus>> NEXT = new EnumMap<>(InjectionStatus.class);
    static {
        allow(InjectionStatus.IDLE, InjectionStatus.SCANNING, InjectionStatus.TARGET_SELECTED);
        allow(InjectionStatus.SCANNING, InjectionStatus.IDLE, InjectionStatus.TARGET_SELECTED, InjectionStatus.FAILED);
        allow(InjectionStatus.TARGET_SELECTED, InjectionStatus.SCANNING, InjectionStatus.TARGET_SELECTED, InjectionStatus.VALIDATING, InjectionStatus.IDLE, InjectionStatus.FAILED);
        allow(InjectionStatus.VALIDATING, InjectionStatus.ATTACHING, InjectionStatus.FAILED);
        allow(InjectionStatus.ATTACHING, InjectionStatus.LOADING_AGENT, InjectionStatus.FAILED);
        allow(InjectionStatus.LOADING_AGENT, InjectionStatus.INITIALIZING, InjectionStatus.FAILED);
        allow(InjectionStatus.INITIALIZING, InjectionStatus.DETECTING_MINECRAFT, InjectionStatus.FAILED);
        allow(InjectionStatus.DETECTING_MINECRAFT, InjectionStatus.REGISTERING_HOOKS, InjectionStatus.FAILED);
        allow(InjectionStatus.REGISTERING_HOOKS, InjectionStatus.VERIFYING, InjectionStatus.INITIALIZING_CLICKGUI, InjectionStatus.FAILED);
        allow(InjectionStatus.VERIFYING, InjectionStatus.INITIALIZING_CLICKGUI, InjectionStatus.READY, InjectionStatus.FAILED);
        allow(InjectionStatus.INITIALIZING_CLICKGUI, InjectionStatus.VERIFYING, InjectionStatus.READY, InjectionStatus.FAILED);
        allow(InjectionStatus.READY, InjectionStatus.IDLE, InjectionStatus.SCANNING, InjectionStatus.TARGET_SELECTED);
        allow(InjectionStatus.FAILED, InjectionStatus.IDLE, InjectionStatus.SCANNING, InjectionStatus.TARGET_SELECTED);
    }

    private static void allow(InjectionStatus from, InjectionStatus... to) {
        NEXT.put(from, to.length == 0 ? EnumSet.noneOf(InjectionStatus.class) : EnumSet.of(to[0], to));
    }

    private InjectionStatus status = InjectionStatus.IDLE;

    public synchronized InjectionStatus status() { return status; }

    public static boolean allowed(InjectionStatus from, InjectionStatus to) { return NEXT.get(from).contains(to); }

    /** @throws IllegalStateException on a transition that does not correspond to real progress */
    public synchronized void moveTo(InjectionStatus to) {
        if (to == status) return;
        if (!allowed(status, to)) throw new IllegalStateException("Illegal transition " + status + " -> " + to);
        status = to;
    }

    /** Moves only when the transition is allowed; returns false instead of throwing (agent-reported stages). */
    public synchronized boolean advance(InjectionStatus to) {
        if (status.terminal() || !allowed(status, to)) return false;
        status = to;
        return true;
    }
}
