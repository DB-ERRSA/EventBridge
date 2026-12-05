package com.eventbridge.common.net.payload;

public final class AdminKickRequest {
    public String serverName;
    public String mode; // "TO_HUB" or "DISCONNECT" (reuse your KickMode enum if you prefer)

}

