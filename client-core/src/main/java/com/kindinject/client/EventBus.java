package com.kindinject.client;

import com.kindinject.client.event.Event;
import com.kindinject.client.event.EventListener;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Type keyed event bus. Listeners are isolated: one failing listener is reported and does not stop
 * the others. Exact class match (no hierarchy walk) keeps dispatch cheap on the render thread,
 * except that {@link com.kindinject.client.event.InputEvent} subscribers also receive key events.
 */
public final class EventBus {

    public interface ErrorHandler {
        void onListenerError(Event event, Object listener, Throwable error);
    }

    private final Map<Class<?>, CopyOnWriteArrayList<EventListener<?>>> listeners =
            new ConcurrentHashMap<Class<?>, CopyOnWriteArrayList<EventListener<?>>>();
    private final ErrorHandler errorHandler;
    private volatile boolean active = true;

    public EventBus(ErrorHandler errorHandler) {
        this.errorHandler = errorHandler;
    }

    public <T extends Event> void subscribe(Class<T> type, EventListener<T> listener) {
        CopyOnWriteArrayList<EventListener<?>> list = listeners.get(type);
        if (list == null) {
            listeners.putIfAbsent(type, new CopyOnWriteArrayList<EventListener<?>>());
            list = listeners.get(type);
        }
        list.addIfAbsent(listener);
    }

    public <T extends Event> void unsubscribe(Class<T> type, EventListener<T> listener) {
        CopyOnWriteArrayList<EventListener<?>> list = listeners.get(type);
        if (list != null) list.remove(listener);
    }

    public int listenerCount(Class<? extends Event> type) {
        CopyOnWriteArrayList<EventListener<?>> list = listeners.get(type);
        return list == null ? 0 : list.size();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public <T extends Event> T post(T event) {
        if (!active) return event;
        dispatch(event.getClass(), event);
        Class<?> sup = event.getClass().getSuperclass();
        if (sup != null && sup != Event.class && sup != Object.class) dispatch(sup, event);
        return event;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void dispatch(Class<?> type, Event event) {
        CopyOnWriteArrayList<EventListener<?>> list = listeners.get(type);
        if (list == null) return;
        for (EventListener l : list) {
            try {
                l.on(event);
            } catch (Throwable t) {
                if (errorHandler != null) errorHandler.onListenerError(event, l, t);
            }
        }
    }

    /** Stops dispatch and drops all listeners. */
    public void shutdown() {
        active = false;
        listeners.clear();
    }

    public boolean isActive() { return active; }
}
