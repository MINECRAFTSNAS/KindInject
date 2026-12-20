package com.kindinject.injector.logging;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Thread-safe logger for the injector. Entries go to listeners (the UI, which marshals onto the EDT
 * itself) and to a size-rolled file: logs/injector.log, injector.1.log ... injector.N.log.
 */
public final class InjectorLogger {

    public enum Level { DEBUG, INFO, SUCCESS, WARN, ERROR }

    public record Entry(LocalDateTime time, Level level, String source, String message) {
        private static final DateTimeFormatter F = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");
        public String format() { return "[" + F.format(time) + "] [" + level + "] " + (source == null ? "" : "[" + source + "] ") + message; }
    }

    public interface Listener { void onEntry(Entry e); }

    private final List<Listener> listeners = new CopyOnWriteArrayList<>();
    private final File dir;
    private final long maxBytes;
    private final int keep;
    private Writer out;
    private File current;

    public InjectorLogger(File dir, long maxBytes, int keep) {
        this.dir = dir;
        this.maxBytes = maxBytes;
        this.keep = keep;
        if (dir != null) {
            dir.mkdirs();
            current = new File(dir, "injector.log");
            open();
        }
    }

    public static InjectorLogger memoryOnly() { return new InjectorLogger(null, 0, 0); }

    public File file() { return current; }

    public void addListener(Listener l) { listeners.add(l); }

    public void debug(String m) { log(Level.DEBUG, null, m); }
    public void info(String m) { log(Level.INFO, null, m); }
    public void success(String m) { log(Level.SUCCESS, null, m); }
    public void warn(String m) { log(Level.WARN, null, m); }
    public void error(String m) { log(Level.ERROR, null, m); }

    public void error(String m, Throwable t) {
        log(Level.ERROR, null, t == null ? m : m + System.lineSeparator() + stack(t));
    }

    public void log(Level level, String source, String message) {
        Entry e = new Entry(LocalDateTime.now(), level, source, message);
        writeFile(e);
        for (Listener l : listeners) {
            try { l.onEntry(e); } catch (RuntimeException ignored) { /* a broken listener must not stop logging */ }
        }
    }

    public static String stack(Throwable t) {
        StringWriter sw = new StringWriter();
        t.printStackTrace(new PrintWriter(sw));
        return sw.toString().trim();
    }

    private synchronized void writeFile(Entry e) {
        if (out == null) return;
        try {
            out.write(e.format());
            out.write(System.lineSeparator());
            out.flush();
            if (current.length() > maxBytes) roll();
        } catch (IOException ex) {
            System.err.println("Injector log file failed: " + ex);
            out = null;
        }
    }

    private void open() {
        try {
            out = Files.newBufferedWriter(current.toPath(), StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            System.err.println("Cannot open injector log " + current + ": " + e);
            out = null;
        }
    }

    private void roll() throws IOException {
        out.close();
        for (int i = keep; i >= 1; i--) {
            File src = i == 1 ? current : new File(dir, "injector." + (i - 1) + ".log");
            File dst = new File(dir, "injector." + i + ".log");
            if (src.exists()) {
                if (dst.exists() && !dst.delete()) throw new IOException("cannot delete " + dst);
                if (!src.renameTo(dst)) throw new IOException("cannot rename " + src);
            }
        }
        open();
    }

    public synchronized void close() {
        try { if (out != null) out.close(); } catch (IOException ignored) { /* closing */ }
        out = null;
    }
}
