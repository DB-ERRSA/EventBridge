package com.eventbridge.velocity.event.spleef;

import java.util.Map;

public final class SpleefParams {
    public String arenaId = "spleef";
    public int minPlayers = 2;
    public int maxPlayers = 16;
    public int countdownSeconds = 10;
    public int deathY = -59;

    public static SpleefParams from(Map<String, String> params) {
        SpleefParams out = new SpleefParams();
        if (params == null) return out;

        out.arenaId = params.getOrDefault("arenaId", out.arenaId);
        out.minPlayers = parseInt(params.get("minPlayers"), out.minPlayers);
        out.maxPlayers = parseInt(params.get("maxPlayers"), out.maxPlayers);
        out.countdownSeconds = parseInt(params.get("countdownSeconds"), out.countdownSeconds);
        out.deathY = parseInt(params.get("deathY"), out.deathY);

        return out;
    }

    private static int parseInt(String s, int fallback) {
        if (s == null || s.isBlank()) return fallback;
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }
}