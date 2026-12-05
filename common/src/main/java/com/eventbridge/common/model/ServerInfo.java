package com.eventbridge.common.model;

import java.util.Map;

public final class ServerInfo {

    public String name;
    public String displayName;
    public EventSummary upcomingEvent;
    public boolean online;
    public boolean adminOpen;
    public boolean open;
    public boolean whitelistEnabled;
    /** Whether this specific viewer currently satisfies the server whitelist gate. */
    public boolean accessAllowed = true;
    public int playerCount;
    public Map<String, Boolean> worldOpenOverrides;
    public Map<String, Boolean> worldWhitelistEnabled;
    /** Per destination, whether this specific viewer satisfies its whitelist gate. */
    public Map<String, Boolean> worldAccess;
    public EventSummary activeEvent;

    public ServerInfo(
            String name,
            String displayName,
            boolean online,
            boolean adminOpen,
            boolean open,
            boolean whitelistEnabled,
            int playerCount,
            EventSummary activeEvent,
            EventSummary upcomingEvent
    ) {
        this.name = name;
        this.displayName = displayName;
        this.online = online;
        this.adminOpen = adminOpen;
        this.open = open;
        this.whitelistEnabled = whitelistEnabled;
        this.playerCount = playerCount;
        this.activeEvent = activeEvent;
        this.upcomingEvent = upcomingEvent;
    }
}
