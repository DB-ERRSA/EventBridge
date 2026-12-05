package com.eventbridge.common.net.payload;

public final class EventActionRequest {
    public String eventId;

    public EventActionRequest() {}

    public EventActionRequest(String eventId) {
        this.eventId = eventId;
    }
}