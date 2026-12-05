package com.eventbridge.common.net.payload;

public final class EventRuntimeStateSnapshot {

    public String eventId;

    public String phase;

    public int alivePlayers;
    public int eliminatedPlayers;
    public int spectators;

    public int countdownSeconds;

    public String winnerName;

    public EventRuntimeStateSnapshot() {}
}