package com.eventbridge.common.net.payload;

import java.util.Set;
import java.util.UUID;

public final class SpleefStartRequest {
    public String eventId;
    public String arenaId;
    public Set<UUID> participants;
    public int countdownSeconds;
    public int deathY;

    public SpleefStartRequest() {}

    public SpleefStartRequest(
            String eventId,
            String arenaId,
            Set<UUID> participants,
            int countdownSeconds,
            int deathY
    ) {
        this.eventId = eventId;
        this.arenaId = arenaId;
        this.participants = participants;
        this.countdownSeconds = countdownSeconds;
        this.deathY = deathY;
    }
}