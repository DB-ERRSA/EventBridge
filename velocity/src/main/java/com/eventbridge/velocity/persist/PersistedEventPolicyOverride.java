package com.eventbridge.velocity.persist;

public final class PersistedEventPolicyOverride {
    public String eventId;
    public String serverName;

    public boolean previousOpen;
    public boolean previousWhitelistEnabled;

    public PersistedEventPolicyOverride() {}
}