package com.eventbridge.common.model;

import java.util.UUID;

public final class ScheduledAction {
    public String id;

    public String serverName;
    public ScheduledActionType action;

    public long executeAtEpochMillis;

    public UUID createdBy;
    public String note;

    // Only relevant for KICK
    public KickMode kickMode;

    public ScheduledAction() {}

    public ScheduledAction(
            String id,
            String serverName,
            ScheduledActionType action,
            long executeAtEpochMillis,
            UUID createdBy,
            String note,
            KickMode kickMode
    ) {
        this.id = id;
        this.serverName = serverName;
        this.action = action;
        this.executeAtEpochMillis = executeAtEpochMillis;
        this.createdBy = createdBy;
        this.note = note;
        this.kickMode = kickMode;
    }
}
