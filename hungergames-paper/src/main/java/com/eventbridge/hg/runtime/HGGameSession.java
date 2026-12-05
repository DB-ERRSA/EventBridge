package com.eventbridge.hg.runtime;

import com.eventbridge.common.model.GameRuntimePhase;
import com.eventbridge.common.net.payload.HGStartRequest;
import com.eventbridge.common.runtime.GameResult;
import com.eventbridge.common.runtime.GameSession;
import com.eventbridge.common.runtime.GameSessionSnapshot;
import com.eventbridge.hg.arena.HGArenaDefinitionPaper;

public final class HGGameSession implements GameSession {

    public final String eventId;
    public final String arenaId;
    public final String rulesetId;
    public final HGArenaDefinitionPaper arena;
    public final HGMatchRuntime runtime;

    public HGGameSession(HGStartRequest req, HGArenaDefinitionPaper arena, HGMatchRuntime runtime) {
        this.eventId = req.eventId;
        this.arenaId = req.arenaId;
        this.rulesetId = req.rulesetId;
        this.arena = arena;
        this.runtime = runtime;
    }

    @Override
    public String eventId() {
        return eventId;
    }

    @Override
    public GameSessionSnapshot snapshot() {
        GameSessionSnapshot snap = new GameSessionSnapshot();

        snap.eventId = eventId;
        snap.gameType = "HUNGER_GAMES";
        snap.arenaId = arenaId;
        snap.phase = phase();

        if (runtime != null) {
            snap.alivePlayers = runtime.alivePlayers.size();
            snap.eliminatedPlayers = runtime.eliminatedPlayers.size();
            snap.spectators = runtime.spectators.size();
            snap.paused = runtime.paused;
            snap.ended = runtime.ended;
            snap.winner = runtime.winnerName;
        }

        return snap;
    }

    @Override
    public GameRuntimePhase phase() {
        if (runtime == null) return GameRuntimePhase.WAITING;
        if (runtime.paused) return GameRuntimePhase.PAUSED;
        if (runtime.ended) return GameRuntimePhase.ENDED;
        if (runtime.deathmatchStarted) return GameRuntimePhase.DEATHMATCH;
        if (runtime.gracePeriod) return GameRuntimePhase.GRACE_PERIOD;
        if (runtime.active) return GameRuntimePhase.ACTIVE;
        if (runtime.countdownRunning) return GameRuntimePhase.COUNTDOWN;
        return GameRuntimePhase.WAITING;
    }

    @Override
    public boolean ended() {
        return runtime != null && runtime.ended;
    }

    @Override
    public boolean paused() {
        return runtime != null && runtime.paused;
    }

    public GameResult result() {
        GameResult result = new GameResult();

        result.eventId = eventId;
        result.gameType = "HUNGER_GAMES";

        if (runtime == null) return result;

        result.winnerName = runtime.winnerName;
        result.statsEligible = runtime.statsEligible;
        result.endedNaturally = runtime.endedNaturally;
        result.cancelledByAdmin = runtime.cancelledByAdmin;

        for (var uuid : runtime.participants) {
            int kills = runtime.kills.getOrDefault(uuid, 0);

            int placement;
            if (runtime.alivePlayers.contains(uuid)) {
                placement = 1;
            } else {
                int eliminatedIndex = runtime.placementOrder.indexOf(uuid);
                placement = eliminatedIndex < 0
                        ? runtime.participants.size()
                        : runtime.participants.size() - eliminatedIndex;
            }

            result.killsByPlayer.put(uuid.toString(), kills);
            result.placementByPlayer.put(uuid.toString(), placement);
        }

        return result;
    }

}