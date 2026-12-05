package com.eventbridge.spleef.runtime;

import com.eventbridge.common.net.payload.SpleefStartRequest;
import com.eventbridge.spleef.SpleefPaper;
import com.eventbridge.spleef.arena.SpleefArenaDefinitionPaper;

public final class SpleefGameSessionManager {

    private final SpleefPaper plugin;
    private SpleefGameSession activeSession;

    public SpleefGameSessionManager(SpleefPaper plugin) {
        this.plugin = plugin;
    }

    public void start(SpleefStartRequest req) {
        plugin.startMatch(req);
    }

    public void stop(String reason) {
        plugin.forceStopMatch(reason);
    }

    public void setActiveSession(SpleefGameSession session) {
        this.activeSession = session;
    }

    public SpleefGameSession session() {
        return activeSession;
    }

    public SpleefMatchRuntime activeMatch() {
        return activeSession == null ? null : activeSession.runtime();
    }

    public SpleefArenaDefinitionPaper currentArena() {
        return activeSession == null ? null : activeSession.arena();
    }

    public void clearActiveSession() {
        this.activeSession = null;
    }
}