package com.eventbridge.common.net.payload;

public final class AdminWhitelistListRequest {
    public String serverName;
    /** Null/blank = server whitelist; otherwise destination/world whitelist. */
    public String destinationId;
    public AdminWhitelistListRequest() {}
    public AdminWhitelistListRequest(String serverName) { this(serverName, null); }
    public AdminWhitelistListRequest(String serverName, String destinationId) {
        this.serverName = serverName;
        this.destinationId = destinationId;
    }
}
