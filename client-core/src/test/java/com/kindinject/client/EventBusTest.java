package com.kindinject.client;

import com.kindinject.client.event.EventListener;
import com.kindinject.client.event.KeyEvent;
import com.kindinject.client.event.TickEvent;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EventBusTest {
    @Test
    void deliversByTypeAndIsolatesFailingListeners() {
        List<String> errors = new ArrayList<>();
        EventBus bus = new EventBus((e, l, t) -> errors.add(t.getMessage()));
        List<Long> ticks = new ArrayList<>();
        bus.subscribe(TickEvent.class, (EventListener<TickEvent>) e -> { throw new IllegalStateException("boom"); });
        bus.subscribe(TickEvent.class, (EventListener<TickEvent>) e -> ticks.add(e.tick()));
        List<Integer> keys = new ArrayList<>();
        bus.subscribe(KeyEvent.class, (EventListener<KeyEvent>) e -> keys.add(e.key()));
        bus.post(new TickEvent(7));
        bus.post(new KeyEvent(54, KeyEvent.PRESS));
        assertEquals(List.of(7L), ticks);
        assertEquals(List.of(54), keys);
        assertEquals(List.of("boom"), errors);
        bus.shutdown();
        bus.post(new TickEvent(8));
        assertEquals(1, ticks.size(), "no delivery after shutdown");
    }
}
