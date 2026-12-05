package com.eventbridge.paper;

import java.util.HashMap;
import java.util.Map;

public final class EventWizardSession {
    public String serverName;
    public String gameType;
    public String eventName;
    public long startEpochMillis;
    public Long endEpochMillis;
    public boolean publishToPlayers = true;
    public Map<String, String> params = new HashMap<>();
    public long expiresAtEpochMillis;
    public String description;
    public boolean signupEnabled = true;
    public Integer signupCap;
    public long signupCloseEpochMillis;
    public Integer startDelayMinutes;
}