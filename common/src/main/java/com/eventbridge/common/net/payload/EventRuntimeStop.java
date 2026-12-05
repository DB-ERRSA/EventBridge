package com.eventbridge.common.net.payload;

public final class EventRuntimeStop {
    public String eventId;
    public String reason;

    public EventRuntimeStop() {}

    public EventRuntimeStop(String eventId, String reason) {
        this.eventId = eventId;
        this.reason = reason;
    }
}
