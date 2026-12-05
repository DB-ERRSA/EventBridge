package com.eventbridge.common.net.payload;

public final class AdminWorldPolicySetRequest {
    public String serverName;
    public String destinationId;
    public boolean open;

    public AdminWorldPolicySetRequest() {}

    public AdminWorldPolicySetRequest(String serverName, String destinationId, boolean open) {
        this.serverName = serverName;
        this.destinationId = destinationId;
        this.open = open;
    }
}
