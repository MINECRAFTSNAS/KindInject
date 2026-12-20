package com.kindinject.common;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HandshakeMessageTest {
    @Test
    void roundTrip() {
        HandshakeMessage m = new HandshakeMessage("abc123", Stage.HOOKS_REGISTERED.name(), StageResult.OK, "4 hooks; 中文 ok");
        HandshakeMessage d = HandshakeMessage.decode(m.encode());
        assertEquals("abc123", d.token());
        assertEquals(Stage.HOOKS_REGISTERED, d.stage());
        assertEquals(StageResult.OK, d.result());
        assertEquals("4 hooks; 中文 ok", d.message());
    }

    @Test
    void logLine() {
        HandshakeMessage d = HandshakeMessage.decode(new HandshakeMessage("t", HandshakeMessage.LOG, StageResult.INFO, "hello").encode());
        assertTrue(d.isLog());
        assertNull(d.stage());
    }

    @Test
    void rejectsGarbage() {
        assertThrows(IllegalArgumentException.class, () -> HandshakeMessage.decode("GET / HTTP/1.1"));
        assertThrows(IllegalArgumentException.class, () -> HandshakeMessage.decode("KI1 t NOT_A_STAGE OK aGk="));
        assertThrows(IllegalArgumentException.class, () -> HandshakeMessage.decode(null));
    }

    @Test
    void agentArgs() {
        AgentArgs a = new AgentArgs().put("port", 1234).put("token", "xyz");
        AgentArgs b = AgentArgs.parse(a.encode());
        assertEquals(1234, b.getInt("port", 0));
        assertEquals("xyz", b.get("token"));
        assertThrows(IllegalArgumentException.class, () -> new AgentArgs().put("path", "a;b"));
    }
}
