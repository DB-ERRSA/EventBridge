package com.eventbridge.common.net.payload;

import java.util.Set;
import java.util.UUID;

public final class HGStartRequest {
    public String eventId;
    public String arenaId;
    public String rulesetId;
    public Set<UUID> participants;

    public boolean chestRefillEnabled;
    public int chestRefillDelaySeconds;
    public int countdownSeconds;
    public int graceSeconds;
    public boolean deathmatchEnabled;
    public int deathmatchDelaySeconds;

    public String lootTier;

    public HGStartRequest(
            String eventId,
            String arenaId,
            String rulesetId,
            Set<UUID> participants,
            int countdownSeconds,
            int graceSeconds,
            boolean chestRefillEnabled,
            int chestRefillDelaySeconds,
            boolean deathmatchEnabled,
            int deathmatchDelaySeconds,
            String lootTier
    ) {
        this.eventId = eventId;
        this.arenaId = arenaId;
        this.rulesetId = rulesetId;
        this.participants = participants;
        this.countdownSeconds = countdownSeconds;
        this.graceSeconds = graceSeconds;
        this.chestRefillEnabled = chestRefillEnabled;
        this.chestRefillDelaySeconds = chestRefillDelaySeconds;
        this.deathmatchEnabled = deathmatchEnabled;
        this.deathmatchDelaySeconds = deathmatchDelaySeconds;
        this.lootTier = lootTier;
    }
}