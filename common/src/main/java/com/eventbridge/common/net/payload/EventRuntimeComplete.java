package com.eventbridge.common.net.payload;

import java.util.HashMap;
import java.util.Map;

public final class EventRuntimeComplete {
    public String eventId;
    public String winnerName;

    public boolean statsEligible;
    public boolean endedNaturally;
    public boolean cancelledByAdmin;

    public Map<String, Integer> killsByPlayer = new HashMap<>();
    public Map<String, Integer> placementByPlayer = new HashMap<>();

    public EventRuntimeComplete() {}

    public EventRuntimeComplete(String eventId, String winnerName) {
        this.eventId = eventId;
        this.winnerName = winnerName;
    }
}