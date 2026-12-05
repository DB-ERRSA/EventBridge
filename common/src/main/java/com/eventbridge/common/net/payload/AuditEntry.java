package com.eventbridge.common.net.payload;

import java.util.List;

public final class AuditEntry {
    public long atEpochMillis;
    public String actorUuid;  // UUID string
    public String action;     // "OPEN", "CLOSE", "WHITELIST_ON", "WHITELIST_OFF", "KICK", etc
    public String serverName;
    public String detail;     // optional

    public AuditEntry() {}

    public AuditEntry(long atEpochMillis, String actorUuid, String action, String serverName, String detail) {
        this.atEpochMillis = atEpochMillis;
        this.actorUuid = actorUuid;
        this.action = action;
        this.serverName = serverName;
        this.detail = detail;
    }
}


