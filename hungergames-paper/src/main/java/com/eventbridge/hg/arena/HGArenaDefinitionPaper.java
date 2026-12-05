package com.eventbridge.hg.arena;

import org.bukkit.Location;

import java.util.ArrayList;
import java.util.List;

public final class HGArenaDefinitionPaper {
    public String id;
    public String displayName;
    public String worldName;

    public int minPlayers;
    public int maxPlayers;

    public Location lobbySpawn;
    public Location spectatorSpawn;
    public List<Location> playerSpawns = new ArrayList<>();
    public Location deathmatchCenter;
    public org.bukkit.Location boundsPos1;
    public org.bukkit.Location boundsPos2;
}