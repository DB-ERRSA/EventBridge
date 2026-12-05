package com.eventbridge.common.model;


public enum GameRuntimePhase {
    WAITING,
    COUNTDOWN,
    GRACE_PERIOD,
    ACTIVE,
    DEATHMATCH,
    ENDED,
    CLEANUP,
    CANCELLED,
    PAUSED
}