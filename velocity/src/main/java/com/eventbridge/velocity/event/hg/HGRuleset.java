package com.eventbridge.velocity.event.hg;

public final class HGRuleset {

    public final String id;
    public final String displayName;

    public final int startCountdownSeconds;
    public final int gracePeriodSeconds;

    public final boolean chestRefillEnabled;
    public final int chestRefillDelaySeconds;

    public final boolean deathmatchEnabled;
    public final int deathmatchDelaySeconds;

    public final int minPlayersToStart;
    public final int maxPlayers;

    public final String lootTier;

    public HGRuleset(
            String id,
            String displayName,
            int startCountdownSeconds,
            int gracePeriodSeconds,
            boolean chestRefillEnabled,
            int chestRefillDelaySeconds,
            boolean deathmatchEnabled,
            int deathmatchDelaySeconds,
            int minPlayersToStart,
            int maxPlayers,
            String lootTier
    ) {
        this.id = id;
        this.displayName = displayName;
        this.startCountdownSeconds = startCountdownSeconds;
        this.gracePeriodSeconds = gracePeriodSeconds;
        this.chestRefillEnabled = chestRefillEnabled;
        this.chestRefillDelaySeconds = chestRefillDelaySeconds;
        this.deathmatchEnabled = deathmatchEnabled;
        this.deathmatchDelaySeconds = deathmatchDelaySeconds;
        this.minPlayersToStart = minPlayersToStart;
        this.maxPlayers = maxPlayers;
        this.lootTier = lootTier;
    }
}