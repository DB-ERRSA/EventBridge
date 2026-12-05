package com.eventbridge.common.net.payload;

import java.util.List;

public final class AuditSnapshot {
    public List<AuditEntry> entries;

    public AuditSnapshot() {}
    public AuditSnapshot(List<AuditEntry> entries) { this.entries = entries; }
}

