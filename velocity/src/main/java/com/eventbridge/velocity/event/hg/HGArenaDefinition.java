package com.eventbridge.velocity.event.hg;

public final class HGArenaDefinition {
    public final String id;
    public final String displayName;
    public final String worldName;
    public final boolean enabled;

    public final int minPlayers;
    public final int maxPlayers;

    public HGArenaDefinition(
            String id,
            String displayName,
            String worldName,
            boolean enabled,
            int minPlayers,
            int maxPlayers
    ) {
        this.id = id;
        this.displayName = displayName;
        this.worldName = worldName;
        this.enabled = enabled;
        this.minPlayers = minPlayers;
        this.maxPlayers = maxPlayers;
    }
}