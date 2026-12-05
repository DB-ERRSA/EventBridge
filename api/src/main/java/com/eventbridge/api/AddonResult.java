package com.eventbridge.api;

/** EventBridge displays a failure to the event administrator. */
public record AddonResult(boolean ok, String message) {
    public static AddonResult success() { return new AddonResult(true, "OK"); }
    public static AddonResult failure(String message) { return new AddonResult(false, message); }
}
