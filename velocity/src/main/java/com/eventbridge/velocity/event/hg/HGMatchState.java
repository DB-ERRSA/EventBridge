package com.eventbridge.velocity.event.hg;

public enum HGMatchState {
    WAITING,
    COUNTDOWN,
    GRACE_PERIOD,
    ACTIVE,
    DEATHMATCH,
    ENDING,
    ENDED,
    CANCELLED
}