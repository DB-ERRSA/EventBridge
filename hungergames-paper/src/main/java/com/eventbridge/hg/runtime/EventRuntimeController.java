package com.eventbridge.hg.runtime;

public interface EventRuntimeController {
    void start();
    void stop(String reason);
    void cleanup();
    void sendState(String phase, int countdown, String winner);
    boolean isRunning();
}