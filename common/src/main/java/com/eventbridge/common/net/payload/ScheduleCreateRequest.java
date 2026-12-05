package com.eventbridge.common.net.payload;

public final class ScheduleCreateRequest {
    public String serverName;
    public String action; // "OPEN" | "CLOSE" | "KICK"
    public long executeAtEpochMillis;

    // optional
    public String note;
    public String kickMode; // "TO_HUB" | "DISCONNECT"

    public ScheduleCreateRequest() {}

    public ScheduleCreateRequest(String serverName, String action, long executeAtEpochMillis, String note, String kickMode) {
        this.serverName = serverName;
        this.action = action;
        this.executeAtEpochMillis = executeAtEpochMillis;
        this.note = note;
        this.kickMode = kickMode;
    }
}
