package com.eventbridge.common.net.payload;

public final class EventCalendarRequest {
    public boolean includeUnpublished;

    public EventCalendarRequest() {}

    public EventCalendarRequest(boolean includeUnpublished) {
        this.includeUnpublished = includeUnpublished;
    }
}