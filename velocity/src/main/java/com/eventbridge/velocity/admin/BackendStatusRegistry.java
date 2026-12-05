package com.eventbridge.velocity.admin;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class BackendStatusRegistry {

    private final Map<String, Boolean> status = new ConcurrentHashMap<>();

    public void set(String server, boolean open) {
        if (server == null) return;
        status.put(server.toLowerCase(), open);
    }

    public boolean isOpen(String server) {
        if (server == null) return true;
        return status.getOrDefault(server.toLowerCase(), true);
    }
}
