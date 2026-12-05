package com.eventbridge.velocity.event.hg;

import java.util.Map;

public final class HungerGamesParams {
    public final String arenaId;
    public final String rulesetId;

    public final int minPlayers;
    public final int maxPlayers;
    public final int graceSeconds;
    public final int countdownSeconds;

    public final boolean chestRefillEnabled;
    public final int chestRefillDelaySeconds;

    public final boolean deathmatchEnabled;
    public final int deathmatchDelaySeconds;

    public final String lootTier;

    private HungerGamesParams(
            String arenaId,
            String rulesetId,
            int minPlayers,
            int maxPlayers,
            int graceSeconds,
            int countdownSeconds,
            boolean chestRefillEnabled,
            int chestRefillDelaySeconds,
            boolean deathmatchEnabled,
            int deathmatchDelaySeconds,
            String lootTier
    ) {
        this.arenaId = arenaId;
        this.rulesetId = rulesetId;
        this.minPlayers = minPlayers;
        this.maxPlayers = maxPlayers;
        this.graceSeconds = graceSeconds;
        this.countdownSeconds = countdownSeconds;
        this.chestRefillEnabled = chestRefillEnabled;
        this.chestRefillDelaySeconds = chestRefillDelaySeconds;
        this.deathmatchEnabled = deathmatchEnabled;
        this.deathmatchDelaySeconds = deathmatchDelaySeconds;
        this.lootTier = lootTier;
    }

    public static HungerGamesParams from(Map<String, String> params) {
        String arenaId = get(params, "arenaId");
        String rulesetId = get(params, "rulesetId");

        int minPlayers = getInt(params, "minPlayers", 4);
        int maxPlayers = getInt(params, "maxPlayers", 24);
        int graceSeconds = getInt(params, "graceSeconds", 30);
        int countdownSeconds = getInt(params, "countdownSeconds", 15);

        boolean chestRefillEnabled = getBool(params, "chestRefillEnabled", true);
        int chestRefillDelaySeconds = getInt(params, "chestRefillDelaySeconds", 300);

        boolean deathmatchEnabled = getBool(params, "deathmatchEnabled", true);
        int deathmatchDelaySeconds = getInt(params, "deathmatchDelaySeconds", 900);

        String lootTier = get(params, "lootTier");
        if (lootTier == null || lootTier.isBlank()) {
            lootTier = "standard";
        }

        return new HungerGamesParams(
                arenaId,
                rulesetId,
                minPlayers,
                maxPlayers,
                graceSeconds,
                countdownSeconds,
                chestRefillEnabled,
                chestRefillDelaySeconds,
                deathmatchEnabled,
                deathmatchDelaySeconds,
                lootTier
        );
    }

    private static String get(Map<String, String> params, String key) {
        if (params == null || key == null) return null;
        return params.get(key);
    }

    private static int getInt(Map<String, String> params, String key, int defaultValue) {
        String value = get(params, key);
        if (value == null || value.trim().isEmpty()) return defaultValue;
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            return defaultValue;
        }
    }

    private static boolean getBool(Map<String, String> params, String key, boolean defaultValue) {
        String value = get(params, key);
        if (value == null || value.trim().isEmpty()) return defaultValue;
        return Boolean.parseBoolean(value.trim());
    }
}