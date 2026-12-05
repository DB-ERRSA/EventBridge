package com.eventbridge.velocity.persist;

import java.util.Map;

public final class PersistedEventDefinition {
    public String id;
    public String name;
    public String serverName;
    public String gameType;
    public long startEpochMillis;
    public Long endEpochMillis;
    public Map<String, String> params;
    public boolean publishToPlayers;
    public String status;
    public Long createdEpochMillis;
    public String createdBy;
    public String description;

    public PersistedEventDefinition() {}
}