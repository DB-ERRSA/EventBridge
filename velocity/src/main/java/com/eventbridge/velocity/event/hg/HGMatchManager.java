package com.eventbridge.velocity.event.hg;

import com.eventbridge.common.model.EventDefinition;
import com.eventbridge.velocity.event.StartResult;
import com.eventbridge.velocity.event.StopResult;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.UUID;
import com.eventbridge.velocity.event.ValidationResult;

public final class HGMatchManager {
    private final Map<String, HGMatch> matchesByEventId = new ConcurrentHashMap<>();
    private final Map<String, String> eventIdByServerName = new ConcurrentHashMap<>();
    private final Map<String, String> eventIdByArenaId = new ConcurrentHashMap<>();

    public ValidationResult enrollPlayer(String eventId, UUID playerId) {
        if (isBlank(eventId)) {
            return ValidationResult.fail("eventId was missing.");
        }
        if (playerId == null) {
            return ValidationResult.fail("playerId was null.");
        }

        HGMatch match = matchesByEventId.get(eventId);
        if (match == null) {
            return ValidationResult.fail("No Hunger Games match exists for that event.");
        }

        if (match.enrolledPlayers.contains(playerId)) {
            return ValidationResult.fail("Player is already enrolled.");
        }

        match.enrolledPlayers.add(playerId);
        return ValidationResult.ok();
    }

    public boolean isPlayerEnrolled(String eventId, UUID playerId) {
        if (isBlank(eventId) || playerId == null) return false;

        HGMatch match = matchesByEventId.get(eventId);
        if (match == null) return false;

        return match.enrolledPlayers.contains(playerId);
    }

    public int enrolledCount(String eventId) {
        if (isBlank(eventId)) return 0;

        HGMatch match = matchesByEventId.get(eventId);
        if (match == null) return 0;

        return match.enrolledPlayers.size();
    }

    public java.util.Collection<HGMatch> allMatches() {
        return matchesByEventId.values();
    }

    public StartResult startMatch(EventDefinition def, HungerGamesParams params) {
        if (def == null) {
            return StartResult.fail("Event definition was null.");
        }
        if (params == null) {
            return StartResult.fail("Hunger Games params were null.");
        }
        if (isBlank(def.id)) {
            return StartResult.fail("Event id was missing.");
        }
        if (isBlank(def.serverName)) {
            return StartResult.fail("Server name was missing.");
        }
        if (isBlank(params.arenaId)) {
            return StartResult.fail("arenaId is required.");
        }
        if (isBlank(params.rulesetId)) {
            return StartResult.fail("rulesetId is required.");
        }

        if (matchesByEventId.containsKey(def.id)) {
            return StartResult.fail("A Hunger Games match already exists for this event.");
        }

        String existingServerEventId = eventIdByServerName.get(def.serverName.toLowerCase());
        if (existingServerEventId != null) {
            return StartResult.fail("A Hunger Games match is already active on server " + def.serverName + ".");
        }

        String existingArenaEventId = eventIdByArenaId.get(params.arenaId.toLowerCase());
        if (existingArenaEventId != null) {
            return StartResult.fail("Arena " + params.arenaId + " is already in use.");
        }

        HGMatch match = new HGMatch(def, params);
        matchesByEventId.put(def.id, match);
        eventIdByServerName.put(def.serverName.toLowerCase(), def.id);
        eventIdByArenaId.put(params.arenaId.toLowerCase(), def.id);
        match.state = HGMatchState.COUNTDOWN;
        match.startedEpochMillis = System.currentTimeMillis();

        return StartResult.ok();
    }

    public java.util.List<String> tickMatches() {
        return java.util.Collections.emptyList();
    }

    public StopResult stopMatch(EventDefinition def) {
        if (def == null) {
            return StopResult.fail("Event definition was null.");
        }
        if (isBlank(def.id)) {
            return StopResult.fail("Event id was missing.");
        }

        HGMatch match = matchesByEventId.remove(def.id);
        if (match == null) {
            return StopResult.ok();
        }

        match.state = HGMatchState.CANCELLED;
        match.endedEpochMillis = System.currentTimeMillis();

        if (!isBlank(match.serverName)) {
            eventIdByServerName.remove(match.serverName.toLowerCase());
        }
        if (!isBlank(match.arenaId)) {
            eventIdByArenaId.remove(match.arenaId.toLowerCase());
        }

        return StopResult.ok();
    }

    public HGMatch getByEventId(String eventId) {
        if (eventId == null) return null;
        return matchesByEventId.get(eventId);
    }

    public boolean hasActiveMatchOnServer(String serverName) {
        if (isBlank(serverName)) return false;
        return eventIdByServerName.containsKey(serverName.toLowerCase());
    }

    public boolean isArenaInUse(String arenaId) {
        if (isBlank(arenaId)) return false;
        return eventIdByArenaId.containsKey(arenaId.toLowerCase());
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
