package com.eventbridge.common.net.payload;

import com.eventbridge.common.model.EventSummary;
import java.util.List;
import java.util.Map;
import java.util.Set;


public final class EventCalendarSnapshot {
    public List<EventSummary> running;
    public List<EventSummary> upcoming;
    public long nowEpochMillis;
    public Map<String, Integer> signupCounts;
    public Set<String> viewerSignedUp;

    public EventCalendarSnapshot() {}

    public EventCalendarSnapshot(List<EventSummary> running, List<EventSummary> upcoming, long nowEpochMillis) {
        this.running = running;
        this.upcoming = upcoming;
        this.nowEpochMillis = nowEpochMillis;
    }
}