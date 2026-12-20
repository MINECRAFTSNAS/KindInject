package com.kindinject.injector;

import com.kindinject.common.HandshakeMessage;
import com.kindinject.common.Stage;
import com.kindinject.common.StageResult;
import com.kindinject.injector.attach.HandshakeServer;
import com.kindinject.injector.attach.InjectionStateMachine;
import com.kindinject.injector.attach.InjectionStatus;
import com.kindinject.injector.logging.InjectorLogger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class InjectorCoreTest {

    @Test
    void stateMachineAllowsOnlyRealProgress() {
        InjectionStateMachine sm = new InjectionStateMachine();
        assertThrows(IllegalStateException.class, () -> sm.moveTo(InjectionStatus.READY));
        sm.moveTo(InjectionStatus.TARGET_SELECTED);
        sm.moveTo(InjectionStatus.VALIDATING);
        assertThrows(IllegalStateException.class, () -> sm.moveTo(InjectionStatus.READY), "cannot skip attach");
        sm.moveTo(InjectionStatus.ATTACHING);
        sm.moveTo(InjectionStatus.LOADING_AGENT);
        sm.moveTo(InjectionStatus.INITIALIZING);
        assertFalse(sm.advance(InjectionStatus.READY), "READY needs verification stages");
        assertTrue(sm.advance(InjectionStatus.DETECTING_MINECRAFT));
        assertTrue(sm.advance(InjectionStatus.REGISTERING_HOOKS));
        assertTrue(sm.advance(InjectionStatus.VERIFYING));
        assertTrue(sm.advance(InjectionStatus.INITIALIZING_CLICKGUI));
        assertTrue(sm.advance(InjectionStatus.READY));
        assertFalse(sm.advance(InjectionStatus.FAILED), "terminal");
        sm.moveTo(InjectionStatus.TARGET_SELECTED);
        for (InjectionStatus s : InjectionStatus.values()) {
            if (s != InjectionStatus.IDLE && s != InjectionStatus.TARGET_SELECTED && s != InjectionStatus.SCANNING && !s.terminal())
                assertTrue(InjectionStateMachine.allowed(s, InjectionStatus.FAILED), s + " must be able to fail");
        }
    }

    @Test
    void handshakeAcceptsOnlyTokenLines() throws Exception {
        HandshakeServer hs = new HandshakeServer();
        List<HandshakeMessage> got = new ArrayList<>();
        List<String> rejected = new ArrayList<>();
        CountDownLatch closed = new CountDownLatch(1);
        Thread t = new Thread(() -> {
            try {
                hs.serve(5000, new HandshakeServer.Handler() {
                    public void onMessage(HandshakeMessage m) { got.add(m); }
                    public void onRejected(String r) { rejected.add(r); }
                    public void onClosed() { closed.countDown(); }
                });
            } catch (Exception e) { closed.countDown(); }
        });
        t.start();
        try (Socket s = new Socket(InetAddress.getLoopbackAddress(), hs.port())) {
            Writer w = new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8);
            w.write(new HandshakeMessage(hs.token(), Stage.AGENT_LOADED.name(), StageResult.OK, "hi").encode() + "\n");
            w.write(new HandshakeMessage("forged", Stage.COMPLETE.name(), StageResult.OK, "x").encode() + "\n");
            w.write("garbage\n");
            w.flush();
        }
        assertTrue(closed.await(5, TimeUnit.SECONDS));
        hs.close();
        assertEquals(1, got.size());
        assertEquals(Stage.AGENT_LOADED, got.get(0).stage());
        assertEquals(2, rejected.size());
        assertEquals(48, hs.token().length());
    }

    @Test
    void loggerWritesAndRolls(@TempDir File dir) throws Exception {
        InjectorLogger log = new InjectorLogger(dir, 2000, 2);
        List<InjectorLogger.Entry> seen = new ArrayList<>();
        log.addListener(seen::add);
        for (int i = 0; i < 100; i++) log.info("line " + i + " xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx");
        log.error("failure", new IllegalStateException("bad"));
        log.close();
        assertEquals(101, seen.size());
        assertTrue(new File(dir, "injector.log").isFile());
        assertTrue(new File(dir, "injector.1.log").isFile());
        assertFalse(new File(dir, "injector.3.log").exists());
        assertTrue(seen.get(100).message().contains("IllegalStateException"), "stack trace included");
        assertTrue(seen.get(0).format().matches("\\[\\d\\d:\\d\\d:\\d\\d\\.\\d{3}\\] \\[INFO\\] line 0.*"));
    }
}
