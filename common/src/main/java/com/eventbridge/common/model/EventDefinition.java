package com.eventbridge.common.model;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.HashSet;
import java.util.HashMap;


public final class EventDefinition {
    public String id;

    public String name;
    public String serverName;
    public String gameType;
    public String description;
    public long startEpochMillis;
    public Long endEpochMillis;

    public Map<String, String> params;

    public boolean publishToPlayers;
    public EventStatus status;

    public Long createdEpochMillis;
    public String createdBy;

    public boolean signupEnabled;
    public Integer signupCap;
    public long signupCloseEpochMillis;

    public EventDefinition() {}

    public Set<UUID> signedUpPlayers = new HashSet<>();

    public EventDefinition(
            String id,
            String name,
            String serverName,
            String gameType,
            long startEpochMillis,
            Long endEpochMillis,
            Map<String, String> params,
            boolean publishToPlayers,
            EventStatus status,
            Long createdEpochMillis,
            String createdBy
    ) {
        this.id = id;
        this.name = name;
        this.serverName = serverName;
        this.gameType = gameType;
        this.startEpochMillis = startEpochMillis;
        this.endEpochMillis = endEpochMillis;
        this.params = params;
        this.publishToPlayers = publishToPlayers;
        this.status = status;
        this.createdEpochMillis = createdEpochMillis;
        this.createdBy = createdBy;

    }
}