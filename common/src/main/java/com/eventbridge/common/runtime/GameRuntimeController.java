package com.eventbridge.common.runtime;

public interface GameRuntimeController<T extends GameSession> {

    void start();

    void stop(String reason);

    void pause();

    void resume();

    T session();
}
