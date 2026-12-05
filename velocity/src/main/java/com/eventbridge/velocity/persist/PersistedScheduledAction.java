package com.eventbridge.velocity.persist;

public final class PersistedScheduledAction {
    public String id;
    public String serverName;
    public String action; // "OPEN" | "CLOSE" | "KICK"
    public long executeAtEpochMillis;
    public String createdBy; // UUID string
    public String note;
    public String kickMode; // "TO_HUB" | "DISCONNECT" (optional)

    public PersistedScheduledAction() {}
}
