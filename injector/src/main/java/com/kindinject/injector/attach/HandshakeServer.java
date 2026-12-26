package com.kindinject.injector.attach;

import com.kindinject.common.HandshakeMessage;

import java.io.BufferedReader;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.function.Consumer;

/**
 * One-shot callback listener for a single injection: bound to the loopback interface on an
 * ephemeral port, accepts one agent connection and accepts only lines carrying this attempt's
 * random token. Everything else is reported and dropped.
 */
public final class HandshakeServer implements Closeable {
    private final ServerSocket server;
    private final String token;
    private volatile Socket client;

    public HandshakeServer() throws IOException {
        server = new ServerSocket();
        // Always 127.0.0.1 (the agent connects there first), whatever the IPv6 preference of either JVM
        server.bind(new InetSocketAddress(InetAddress.getByAddress("localhost", new byte[] { 127, 0, 0, 1 }), 0), 1);
        byte[] b = new byte[24];
        new SecureRandom().nextBytes(b);
        token = HexFormat.of().formatHex(b);
    }

    public int port() { return server.getLocalPort(); }
    public String token() { return token; }

    public interface Handler {
        void onMessage(HandshakeMessage m);
        void onRejected(String reason);
        void onClosed();
    }

    /** Waits for the agent connection and dispatches messages. Blocks; run on its own thread. */
    public void serve(int acceptTimeoutMs, Handler h) throws IOException {
        server.setSoTimeout(acceptTimeoutMs);
        Socket s;
        try {
            s = server.accept();
        } catch (SocketTimeoutException e) {
            throw new IOException("Agent did not connect back within " + acceptTimeoutMs / 1000 + " s", e);
        }
        if (!s.getInetAddress().isLoopbackAddress()) {
            s.close();
            h.onRejected("Non-loopback connection refused: " + s.getInetAddress());
            return;
        }
        client = s;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                HandshakeMessage m;
                try {
                    m = HandshakeMessage.decode(line);
                } catch (IllegalArgumentException e) {
                    h.onRejected("Malformed handshake line dropped");
                    continue;
                }
                if (!constantTimeEquals(token, m.token())) {
                    h.onRejected("Handshake line with wrong token dropped");
                    continue;
                }
                h.onMessage(m);
            }
        } finally {
            h.onClosed();
        }
    }

    static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) return false;
        return java.security.MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    public void close() {
        try { if (client != null) client.close(); } catch (IOException ignored) { /* closing */ }
        try { server.close(); } catch (IOException ignored) { /* closing */ }
    }
}
