package com.eventbridge.velocity.event;

public final class EventPolicyOverride {
    public String eventId;
    public String serverName;

    public boolean previousOpen;
    public boolean previousWhitelistEnabled;

    public EventPolicyOverride() {}

    public EventPolicyOverride(
            String eventId,
            String serverName,
            boolean previousOpen,
            boolean previousWhitelistEnabled
    ) {
        this.eventId = eventId;
        this.serverName = serverName;
        this.previousOpen = previousOpen;
        this.previousWhitelistEnabled = previousWhitelistEnabled;
    }
}