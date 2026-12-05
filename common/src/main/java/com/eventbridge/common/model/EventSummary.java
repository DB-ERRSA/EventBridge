package com.eventbridge.common.model;

public final class EventSummary {
    public String id;
    public String name;
    public String serverName;
    public String gameType;

    public long startEpochMillis;
    public Long endEpochMillis;

    public EventStatus status;
    public String description;

    public boolean signupEnabled;
    public Integer signupCap;
    public int signedUpCount;


    public String runtimePhase;

    public Integer runtimeAlivePlayers;
    public Integer runtimeEliminatedPlayers;
    public Integer runtimeSpectators;

    public Integer runtimeCountdownSeconds;

    public String runtimeWinner;

    public EventSummary() {}

    public EventSummary(
            String id,
            String name,
            String serverName,
            String gameType,
            long startEpochMillis,
            Long endEpochMillis,
            EventStatus status,
            String description,
            boolean signupEnabled,
            Integer signupCap,
            int signedUpCount
    ) {
        this.id = id;
        this.name = name;
        this.serverName = serverName;
        this.gameType = gameType;
        this.startEpochMillis = startEpochMillis;
        this.endEpochMillis = endEpochMillis;
        this.status = status;
        this.description = description;
        this.signupEnabled = signupEnabled;
        this.signupCap = signupCap;
        this.signedUpCount = signedUpCount;
    }
}