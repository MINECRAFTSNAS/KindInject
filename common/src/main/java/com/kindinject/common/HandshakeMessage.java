package com.kindinject.common;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * One line of the agent -> injector protocol:
 * <pre>KI1 &lt;token&gt; &lt;STAGE|LOG&gt; &lt;RESULT&gt; &lt;base64 utf-8 message&gt;</pre>
 */
public final class HandshakeMessage {
    public static final String MAGIC = "KI1";
    public static final String LOG = "LOG";

    private final String token;
    private final String stage; // Stage name or LOG
    private final StageResult result;
    private final String message;

    public HandshakeMessage(String token, String stage, StageResult result, String message) {
        this.token = token;
        this.stage = stage;
        this.result = result;
        this.message = message == null ? "" : message;
    }

    public String token() { return token; }
    public String stageName() { return stage; }
    public StageResult result() { return result; }
    public String message() { return message; }

    public boolean isLog() { return LOG.equals(stage); }

    public Stage stage() {
        if (isLog()) return null;
        return Stage.valueOf(stage);
    }

    public String encode() {
        String b64 = Base64.getEncoder().encodeToString(message.getBytes(StandardCharsets.UTF_8));
        return MAGIC + ' ' + token + ' ' + stage + ' ' + result.name() + ' ' + b64;
    }

    /** @throws IllegalArgumentException on any malformed line */
    public static HandshakeMessage decode(String line) {
        if (line == null) throw new IllegalArgumentException("null line");
        String[] parts = line.trim().split(" ", -1);
        if (parts.length != 5 || !MAGIC.equals(parts[0])) {
            throw new IllegalArgumentException("Malformed handshake line");
        }
        String stage = parts[2];
        if (!LOG.equals(stage)) Stage.valueOf(stage); // validate
        StageResult r = StageResult.valueOf(parts[3]);
        String msg = new String(Base64.getDecoder().decode(parts[4]), StandardCharsets.UTF_8);
        return new HandshakeMessage(parts[1], stage, r, msg);
    }
}
