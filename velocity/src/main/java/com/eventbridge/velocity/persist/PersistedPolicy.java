package com.eventbridge.velocity.persist;

import java.util.List;
import java.util.Map;

public final class PersistedPolicy {
    public boolean open = true;
    public boolean whitelistEnabled = false;
    public List<String> whitelist;
    public List<String> bypass;
    public Map<String, Boolean> destinationOpenOverrides;
    public Map<String, Boolean> destinationWhitelistEnabled;
    public Map<String, List<String>> destinationWhitelists;

    public PersistedPolicy() {}
}
