package com.eventbridge.common.net.payload;

public final class EventRuntimeCompleteRequest {
    public String eventId;
    public String winnerName;
    public String reason;

    public EventRuntimeCompleteRequest() {}

    public EventRuntimeCompleteRequest(String eventId, String winnerName, String reason) {
        this.eventId = eventId;
        this.winnerName = winnerName;
        this.reason = reason;
    }
}
