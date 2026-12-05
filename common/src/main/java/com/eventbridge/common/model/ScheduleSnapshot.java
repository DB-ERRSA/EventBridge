package com.eventbridge.common.model;

import java.util.List;

public final class ScheduleSnapshot {
    public List<ScheduledAction> upcoming;

    public ScheduleSnapshot() {}
    public ScheduleSnapshot(List<ScheduledAction> upcoming) {
        this.upcoming = upcoming;
    }
}

