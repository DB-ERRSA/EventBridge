package com.eventbridge.common.net.payload;

import java.util.List;

public final class AdminWhitelistListSnapshot {
    public String serverName;
    /** Null/blank = server whitelist; otherwise destination/world whitelist. */
    public String destinationId;
    public List<String> uuids;
    public AdminWhitelistListSnapshot() {}
    public AdminWhitelistListSnapshot(String serverName, List<String> uuids) { this(serverName, null, uuids); }
    public AdminWhitelistListSnapshot(String serverName, String destinationId, List<String> uuids) {
        this.serverName = serverName;
        this.destinationId = destinationId;
        this.uuids = uuids;
    }
}
