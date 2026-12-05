package com.eventbridge.common.net.payload;

import java.util.Map;

public final class EventCreateRequest {
    public String name;
    public String serverName;
    public String gameType;

    public long startEpochMillis;
    public Long endEpochMillis;

    public Map<String, String> params;

    public boolean publishToPlayers;
    public String description;

    public boolean signupEnabled;
    public Integer signupCap;
    public long signupCloseEpochMillis;

    public EventCreateRequest() {}

    public EventCreateRequest(
            String name,
            String serverName,
            String gameType,
            long startEpochMillis,
            Long endEpochMillis,
            Map<String, String> params,
            boolean publishToPlayers,
            String description
    ) {
        this.name = name;
        this.serverName = serverName;
        this.gameType = gameType;
        this.startEpochMillis = startEpochMillis;
        this.endEpochMillis = endEpochMillis;
        this.params = params;
        this.publishToPlayers = publishToPlayers;
        this.description = description;
    }
}