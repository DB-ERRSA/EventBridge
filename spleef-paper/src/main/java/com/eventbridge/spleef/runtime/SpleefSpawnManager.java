package com.eventbridge.spleef.runtime;

import com.eventbridge.spleef.arena.SpleefArenaDefinitionPaper;
import org.bukkit.Location;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class SpleefSpawnManager {
    private final Map<UUID, Integer> assignedIndex = new HashMap<>();
    private int nextIndex = 0;

    public Location assignSpawn(SpleefArenaDefinitionPaper arena, UUID playerId) {
        if (arena == null || arena.playerSpawns == null || arena.playerSpawns.isEmpty()) {
            return null;
        }

        Integer existing = assignedIndex.get(playerId);
        if (existing != null && existing >= 0 && existing < arena.playerSpawns.size()) {
            return safeSpawn(arena.playerSpawns.get(existing));
        }

        int index = nextIndex % arena.playerSpawns.size();
        nextIndex++;

        assignedIndex.put(playerId, index);
        return safeSpawn(arena.playerSpawns.get(index));
    }

    private Location safeSpawn(Location loc) {
        if (loc == null) return null;

        Location out = loc.clone();

        out.setX(out.getBlockX() + 0.5);
        out.setZ(out.getBlockZ() + 0.5);

        return out;
    }

    public void clearAssignments() {
        assignedIndex.clear();
        nextIndex = 0;
    }
}