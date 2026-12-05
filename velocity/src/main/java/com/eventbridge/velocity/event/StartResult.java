package com.eventbridge.velocity.event;

public final class StartResult {
    public final boolean ok;
    public final String message;

    private StartResult(boolean ok, String message) {
        this.ok = ok;
        this.message = message;
    }

    public static StartResult ok() { return new StartResult(true, "OK"); }
    public static StartResult fail(String msg) { return new StartResult(false, msg); }
}