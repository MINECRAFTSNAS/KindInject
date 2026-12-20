package com.kindinject.client.event;

public interface EventListener<T extends Event> {
    void on(T event);
}
