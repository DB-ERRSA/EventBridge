package com.eventbridge.velocity.admin;

public final class AuditEntry {
    public long at;
    public String actor;     // uuid string
    public String action;    // OPEN/CLOSE/WHITELIST/KICK/SCHED_CREATE/SCHED_DELETE
    public String server;
    public String detail;

    public AuditEntry() {}
    public AuditEntry(long at, String actor, String action, String server, String detail) {
        this.at = at; this.actor = actor; this.action = action; this.server = server; this.detail = detail;
    }
}
