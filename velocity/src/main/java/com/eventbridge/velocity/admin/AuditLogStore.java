package com.eventbridge.velocity.admin;

import com.eventbridge.common.net.payload.AuditEntry;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public final class AuditLogStore {
    private final Deque<AuditEntry> entries = new ArrayDeque<>();
    private final int max;

    public AuditLogStore(int max) {
        this.max = max;
    }

    public synchronized void add(AuditEntry e) {
        entries.addLast(e);
        while (entries.size() > max) entries.removeFirst();
    }

    public synchronized List<AuditEntry> latest() {
        return new ArrayList<>(entries);
    }
}

