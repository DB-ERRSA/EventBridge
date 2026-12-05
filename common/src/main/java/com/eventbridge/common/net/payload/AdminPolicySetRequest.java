package com.eventbridge.common.net.payload;

public final class AdminPolicySetRequest {
    public String serverName;
    public boolean open;

    public AdminPolicySetRequest() {}

    public AdminPolicySetRequest(String serverName, boolean open) {
        this.serverName = serverName;
        this.open = open;
    }
}
