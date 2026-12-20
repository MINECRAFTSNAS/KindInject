package com.kindinject.client;

/** Logger the client core writes to; the agent routes it into Minecraft's own log. */
public interface ClientLogger {
    void info(String msg);
    void warn(String msg);
    void error(String msg, Throwable t);
    void debug(String msg);

    ClientLogger STDOUT = new ClientLogger() {
        public void info(String msg) { System.out.println("[Client] " + msg); }
        public void warn(String msg) { System.out.println("[Client] WARN " + msg); }
        public void error(String msg, Throwable t) { System.out.println("[Client] ERROR " + msg); if (t != null) t.printStackTrace(System.out); }
        public void debug(String msg) { }
    };
}
