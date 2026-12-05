package com.eventbridge.spleef.runtime;

import org.bukkit.Location;
import org.bukkit.block.data.BlockData;

import java.util.*;

public final class SpleefMatchRuntime {

    public String eventId;
    public String arenaId;

    public final Set<UUID> participants = new HashSet<>();
    public final Set<UUID> alivePlayers = new HashSet<>();
    public final Set<UUID> eliminatedPlayers = new HashSet<>();
    public final List<UUID> placementOrder = new ArrayList<>();
    public final Map<Location, BlockData> brokenBlocks = new HashMap<>();

    public int countdownSeconds = 10;
    public int deathY = 50;

    public boolean countdownRunning;
    public boolean active;
    public boolean ended;
    public boolean endedNaturally;
    public boolean cancelledByAdmin;

    public Integer countdownTaskId;
    public Integer fallCheckTaskId;
    public Integer cleanupTaskId;

    public String winnerName;

    public void clearTaskIds() {
        countdownTaskId = null;
        fallCheckTaskId = null;
        cleanupTaskId = null;
    }

    public void rememberBrokenBlock(Location location, BlockData data) {
        if (location == null || data == null) return;
        brokenBlocks.putIfAbsent(location.clone(), data.clone());
    }

}