package com.kindinject.agent;

import com.kindinject.common.HandshakeMessage;
import com.kindinject.common.Stage;
import com.kindinject.common.StageResult;

import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Agent side of the handshake: a TCP connection to the injector's callback listener on the
 * loopback interface. Every line carries the one-time token the injector generated for this
 * attach. When no injector is listening (premain / standalone) reporting is a no-op.
 */
public final class HandshakeManager {
    private final String token;
    private final int port;
    private Socket socket;
    private Writer out;
    private boolean failed;

    public HandshakeManager(int port, String token) {
        this.port = port;
        this.token = token;
    }

    public synchronized boolean connect() {
        if (port <= 0 || token == null) return false;
        try {
            Socket s = new Socket();
            s.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 5000);
            s.setTcpNoDelay(true);
            socket = s;
            out = new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8);
            return true;
        } catch (IOException e) {
            failed = true;
            System.err.println("[Client] Handshake connection to injector on 127.0.0.1:" + port + " failed: " + e);
            return false;
        }
    }

    public boolean connected() { return out != null; }

    public void stage(Stage stage, StageResult result, String message) {
        send(new HandshakeMessage(token, stage.name(), result, message));
    }

    public void log(StageResult level, String message) {
        send(new HandshakeMessage(token, HandshakeMessage.LOG, level, message));
    }

    private synchronized void send(HandshakeMessage m) {
        if (out == null || failed) return;
        try {
            out.write(m.encode());
            out.write('\n');
            out.flush();
        } catch (IOException e) {
            failed = true; // injector closed; game keeps running, local logs keep the record
        }
    }

    public synchronized void close() {
        try { if (socket != null) socket.close(); } catch (IOException ignored) { /* closing */ }
        out = null;
    }
}
