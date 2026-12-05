package com.eventbridge.common.runtime;

import java.util.HashMap;
import java.util.Map;

public final class GameResult {
    public String eventId;
    public String gameType;
    public String winnerName;

    public boolean statsEligible;
    public boolean endedNaturally;
    public boolean cancelledByAdmin;

    public Map<String, Integer> killsByPlayer = new HashMap<>();
    public Map<String, Integer> placementByPlayer = new HashMap<>();

    public GameResult() {}
}