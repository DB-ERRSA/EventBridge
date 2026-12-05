package com.eventbridge.velocity.event.hg;

import com.eventbridge.common.model.EventDefinition;

import java.util.LinkedHashSet;
import java.util.Set;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class HGMatch {
    public final String eventId;
    public final String eventName;
    public final String serverName;

    public final String arenaId;
    public final String rulesetId;

    public HGMatchState state;

    public final int minPlayers;
    public final int maxPlayers;
    public final int graceSeconds;
    public final int countdownSeconds;
    public final boolean chestRefillEnabled;
    public final boolean deathmatchEnabled;

    public final long createdEpochMillis;
    public Long startedEpochMillis;
    public Long endedEpochMillis;

    public final Set<UUID> enrolledPlayers = new HashSet<>();
    public final Set<String> enrolledPlayerIds = new LinkedHashSet<>();
    public final Set<String> alivePlayerIds = new LinkedHashSet<>();
    public final Set<String> eliminatedPlayerIds = new LinkedHashSet<>();
    public final Set<String> spectatorPlayerIds = new LinkedHashSet<>();

    public int lastBroadcastCountdown = -1;
    public boolean activeAnnounced = false;
    public boolean activeHandled = false;

    public HGMatch(EventDefinition def, HungerGamesParams params) {
        this.eventId = def.id;
        this.eventName = def.name;
        this.serverName = def.serverName;

        this.arenaId = params.arenaId;
        this.rulesetId = params.rulesetId;

        this.minPlayers = params.minPlayers;
        this.maxPlayers = params.maxPlayers;
        this.graceSeconds = params.graceSeconds;
        this.countdownSeconds = params.countdownSeconds;
        this.chestRefillEnabled = params.chestRefillEnabled;
        this.deathmatchEnabled = params.deathmatchEnabled;

        this.state = HGMatchState.WAITING;
        this.createdEpochMillis = System.currentTimeMillis();
    }
}