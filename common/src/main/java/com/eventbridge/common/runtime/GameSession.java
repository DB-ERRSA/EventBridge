package com.eventbridge.common.runtime;

import com.eventbridge.common.model.GameRuntimePhase;

public interface GameSession {

    String eventId();

    GameRuntimePhase phase();

    boolean ended();

    boolean paused();

    GameSessionSnapshot snapshot();
}