package com.kindinject.agent;

import com.kindinject.adapter.GameLog;
import com.kindinject.client.ClientLogger;
import com.kindinject.common.StageResult;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.io.Writer;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * Writes "[Client] ..." records into Minecraft's own Log4j logger (so they appear in the game's
 * logs/latest.log), mirrors them to the injector over the handshake and to a local agent log file.
 * Log4j is reached reflectively through the game class loader because 1.8.9 ships log4j
 * 2.0-beta9 and 1.21.11 ships 2.25.x; the agent bundles neither.
 */
public final class AgentLogger implements GameLog, ClientLogger {
    private volatile Object logger;
    private Method info, warn, error, errorT, debug;
    private volatile String bridgeError;
    private final HandshakeManager handshake;
    private Writer file;

    public AgentLogger(HandshakeManager handshake, File agentLogFile) {
        this.handshake = handshake;
        if (agentLogFile != null) {
            try {
                agentLogFile.getParentFile().mkdirs();
                file = new OutputStreamWriter(new FileOutputStream(agentLogFile, true), StandardCharsets.UTF_8);
            } catch (Exception e) {
                file = null;
            }
        }
    }

    /** Binds to the game's Log4j. @return null on success, otherwise the reason it failed */
    public String bindGameLogger(ClassLoader gameLoader) {
        try {
            Class<?> lm = Class.forName("org.apache.logging.log4j.LogManager", true, gameLoader);
            Class<?> lg = Class.forName("org.apache.logging.log4j.Logger", true, gameLoader);
            Object l = lm.getMethod("getLogger", String.class).invoke(null, "KindInject");
            info = lg.getMethod("info", String.class);
            warn = lg.getMethod("warn", String.class);
            error = lg.getMethod("error", String.class);
            errorT = lg.getMethod("error", String.class, Throwable.class);
            debug = lg.getMethod("debug", String.class);
            logger = l;
            bridgeError = null;
            return null;
        } catch (Throwable t) {
            bridgeError = t.toString();
            return bridgeError;
        }
    }

    public boolean gameLoggerBound() { return logger != null; }

    public String bridgeError() { return bridgeError; }

    public void info(String msg) { write(info, "INFO", msg, null); handshake.log(StageResult.INFO, msg); }

    public void warn(String msg) { write(warn, "WARN", msg, null); handshake.log(StageResult.WARN, msg); }

    public void error(String msg, Throwable t) {
        write(t == null ? error : errorT, "ERROR", msg, t);
        handshake.log(StageResult.FAIL, t == null ? msg : msg + "\n" + stack(t));
    }

    public void debug(String msg) { write(debug, "DEBUG", msg, null); }

    /** Agent-file and stdout only: used before the game logger is reachable. */
    public void early(String msg) { write(null, "INFO", msg, null); handshake.log(StageResult.INFO, msg); }

    private void write(Method m, String level, String msg, Throwable t) {
        String line = "[Client] " + msg;
        Object l = logger;
        boolean ok = false;
        if (l != null && m != null) {
            try {
                if (t != null && m == errorT) m.invoke(l, line, t); else m.invoke(l, line);
                ok = true;
            } catch (Throwable e) {
                bridgeError = e.toString();
            }
        }
        if (!ok && !"DEBUG".equals(level)) {
            System.out.println(line); // fallback: game stdout (captured by launchers)
            if (t != null) t.printStackTrace(System.out);
        }
        fileLine(level, line, t);
    }

    private synchronized void fileLine(String level, String line, Throwable t) {
        if (file == null) return;
        try {
            file.write(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS").format(new Date()) + " [" + level + "] " + line + "\n");
            if (t != null) file.write(stack(t));
            file.flush();
        } catch (Exception ignored) {
            file = null;
        }
    }

    static String stack(Throwable t) {
        StringWriter sw = new StringWriter();
        t.printStackTrace(new PrintWriter(sw));
        return sw.toString();
    }
}
