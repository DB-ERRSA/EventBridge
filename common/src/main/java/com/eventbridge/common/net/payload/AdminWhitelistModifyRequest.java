package com.eventbridge.common.net.payload;

public final class AdminWhitelistModifyRequest {
    public String serverName;
    /** Null/blank = server whitelist; otherwise destination/world whitelist. */
    public String destinationId;
    public String targetUuid;
    public boolean add;
}
