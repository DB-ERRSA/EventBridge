package com.eventbridge.common.model;

public final class AdminKickRequest {
    public String serverName;
    public KickMode kickMode;

    public AdminKickRequest() {}
    public AdminKickRequest(String serverName, KickMode kickMode) {
        this.serverName = serverName;
        this.kickMode = kickMode;
    }
}
