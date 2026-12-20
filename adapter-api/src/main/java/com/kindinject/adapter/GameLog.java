package com.kindinject.adapter;

public interface GameLog {
    void info(String message);
    void warn(String message);
    void error(String message, Throwable t);
    void debug(String message);
}
