package com.eventbridge.hg.runtime;

import com.eventbridge.common.net.payload.HGStartRequest;
import com.eventbridge.common.runtime.GameRuntimeController;
import com.eventbridge.hg.HungerGamesPaper;
import com.eventbridge.hg.arena.HGArenaDefinitionPaper;

public final class HGGameSessionManager implements GameRuntimeController<HGGameSession> {

    private final HungerGamesPaper plugin;
    private HGGameSession activeSession;

    public HGGameSessionManager(HungerGamesPaper plugin) {
        this.plugin = plugin;
    }

    @Override
    public void start() {
        // Generic start not used yet. HG starts from HGStartRequest.
    }

    public void start(HGStartRequest req) {
        plugin.startMatch(req);
    }

    @Override
    public void stop(String reason) {
        plugin.forceStopMatch(reason);
    }

    @Override
    public void pause() {
        HGMatchRuntime match = activeMatch();
        if (match == null) return;

        match.paused = true;
        match.pauseReason = "Paused by admin";
        plugin.forceStopMatch(match.pauseReason);
    }

    @Override
    public void resume() {
        // Current MVP resume is handled by starting the paused event again from Velocity.
    }

    @Override
    public HGGameSession session() {
        return activeSession;
    }

    public boolean hasActiveSession() {
        return activeSession != null;
    }

    public HGGameSession activeSession() {
        return activeSession;
    }

    public void setActiveSession(HGGameSession session) {
        this.activeSession = session;
    }

    public void clearActiveSession() {
        this.activeSession = null;
    }

    public HGMatchRuntime activeMatch() {
        return activeSession == null ? null : activeSession.runtime;
    }

    public HGArenaDefinitionPaper currentArena() {
        return activeSession == null ? null : activeSession.arena;
    }
}