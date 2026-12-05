package com.eventbridge.velocity.event;

public final class StopResult {
    public final boolean ok;
    public final String message;

    private StopResult(boolean ok, String message) {
        this.ok = ok;
        this.message = message;
    }

    public static StopResult ok() { return new StopResult(true, "OK"); }
    public static StopResult fail(String msg) { return new StopResult(false, msg); }
}