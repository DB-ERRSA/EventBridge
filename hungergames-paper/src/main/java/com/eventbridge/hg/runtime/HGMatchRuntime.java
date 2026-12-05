package com.eventbridge.hg.runtime;

import java.util.*;

public final class HGMatchRuntime {
    public String eventId;
    public String arenaId;
    public String rulesetId;

    public final Set<UUID> participants = new HashSet<>();
    public final Set<UUID> alivePlayers = new HashSet<>();
    public final Set<UUID> eliminatedPlayers = new HashSet<>();
    public final Set<UUID> spectators = new HashSet<>();

    public Integer borderDamageTaskId;
    public int countdownSeconds = 10;
    public int graceSeconds = 30;
    public boolean statsEligible;
    public boolean cancelledByAdmin;
    public boolean endedNaturally;
    public boolean deathmatchEnabled;
    public int deathmatchDelaySeconds;
    public boolean deathmatchStarted;
    public boolean chestRefillEnabled;
    public int chestRefillDelaySeconds;
    public boolean gracePeriod;
    public boolean countdownRunning;
    public boolean active;
    public boolean ended;
    public Integer countdownTaskId;
    public Integer graceTaskId;
    public Integer chestRefillTaskId;
    public Integer deathmatchTaskId;
    public Integer cleanupTaskId;
    public boolean paused;
    public String pauseReason;
    public final Map<UUID, Integer> kills = new HashMap<>();
    public final List<UUID> placementOrder = new ArrayList<>();
    public final Map<UUID, Long> joinTimeMillis = new HashMap<>();
    public String winnerName;

    public void clearTaskIds() {
        borderDamageTaskId = null;
        countdownTaskId = null;
        graceTaskId = null;
        chestRefillTaskId = null;
        deathmatchTaskId = null;
        cleanupTaskId = null;
    }
}