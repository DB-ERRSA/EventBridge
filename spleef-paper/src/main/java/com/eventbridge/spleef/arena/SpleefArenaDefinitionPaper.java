package com.eventbridge.spleef.arena;

import org.bukkit.Location;
import java.util.ArrayList;
import java.util.List;

public final class SpleefArenaDefinitionPaper {
    public String id;
    public String displayName;
    public String worldName;

    public int minPlayers;
    public int maxPlayers;
    public int deathY;

    public Location lobbySpawn;
    public List<Location> playerSpawns = new ArrayList<>();

    public Location boundsPos1;
    public Location boundsPos2;
}