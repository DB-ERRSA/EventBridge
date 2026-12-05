package com.eventbridge.spleef.runtime;

import com.eventbridge.common.model.GameRuntimePhase;
import com.eventbridge.common.net.payload.SpleefStartRequest;
import com.eventbridge.common.runtime.GameResult;
import com.eventbridge.common.runtime.GameSessionSnapshot;
import com.eventbridge.spleef.arena.SpleefArenaDefinitionPaper;

import java.util.UUID;

public final class SpleefGameSession {

    private final String eventId;
    private final String arenaId;
    private final SpleefArenaDefinitionPaper arena;
    private final SpleefMatchRuntime runtime;

    public SpleefGameSession(
            SpleefStartRequest req,
            SpleefArenaDefinitionPaper arena,
            SpleefMatchRuntime runtime
    ) {
        this.eventId = req.eventId;
        this.arenaId = req.arenaId;
        this.arena = arena;
        this.runtime = runtime;
    }

    public String id() {
        return eventId;
    }

    public String arenaId() {
        return arenaId;
    }

    public SpleefArenaDefinitionPaper arena() {
        return arena;
    }

    public SpleefMatchRuntime runtime() {
        return runtime;
    }

    public GameSessionSnapshot snapshot() {
        GameSessionSnapshot snap = new GameSessionSnapshot();

        snap.eventId = eventId;
        snap.gameType = "SPLEEF";

        if (runtime.ended) {
            snap.phase = GameRuntimePhase.ENDED;
        } else if (runtime.active) {
            snap.phase = GameRuntimePhase.ACTIVE;
        } else if (runtime.countdownRunning) {
            snap.phase = GameRuntimePhase.COUNTDOWN;
        } else {
            snap.phase = GameRuntimePhase.WAITING;
        }

        snap.alivePlayers = runtime.alivePlayers.size();
        snap.eliminatedPlayers = runtime.eliminatedPlayers.size();
        snap.spectators = 0;
        snap.paused = false;
        snap.winner = runtime.winnerName;

        return snap;
    }

    public GameResult result() {
        GameResult result = new GameResult();

        result.eventId = eventId;
        result.gameType = "SPLEEF";
        result.winnerName = runtime.winnerName;
        result.endedNaturally = runtime.endedNaturally;
        result.cancelledByAdmin = runtime.cancelledByAdmin;

        int total = runtime.participants.size();

        for (UUID uuid : runtime.participants) {

            int placement;

            if (runtime.alivePlayers.contains(uuid)) {
                placement = 1;
            } else {
                int idx = runtime.placementOrder.indexOf(uuid);
                placement = idx < 0 ? total : total - idx;
            }

            result.killsByPlayer.put(uuid.toString(), 0);
            result.placementByPlayer.put(uuid.toString(), placement);
        }

        return result;
    }
}