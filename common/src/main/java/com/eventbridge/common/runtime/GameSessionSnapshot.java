package com.eventbridge.common.runtime;

import com.eventbridge.common.model.GameRuntimePhase;

public final class GameSessionSnapshot {
    public String eventId;
    public String gameType;
    public String arenaId;

    public GameRuntimePhase phase;

    public int alivePlayers;
    public int eliminatedPlayers;
    public int spectators;

    public int countdownSeconds;

    public boolean paused;
    public boolean ended;

    public String winner;

    public GameSessionSnapshot() {}
}