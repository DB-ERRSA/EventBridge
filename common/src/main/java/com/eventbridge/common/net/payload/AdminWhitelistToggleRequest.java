package com.eventbridge.common.net.payload;

public final class AdminWhitelistToggleRequest {
    public String serverName;
    /** Null/blank = server whitelist; otherwise destination/world whitelist. */
    public String destinationId;
    public boolean enabled;
    public AdminWhitelistToggleRequest() {}
    public AdminWhitelistToggleRequest(String serverName, boolean enabled) { this(serverName, null, enabled); }
    public AdminWhitelistToggleRequest(String serverName, String destinationId, boolean enabled) {
        this.serverName = serverName;
        this.destinationId = destinationId;
        this.enabled = enabled;
    }
}
