package com.eventbridge.common.net.payload;

public final class BackendStatus {
    public String serverName;
    public boolean open;
    public String reason; // optional

    public BackendStatus() {}
    public BackendStatus(String serverName, boolean open, String reason) {
        this.serverName = serverName;
        this.open = open;
        this.reason = reason;
    }
}
