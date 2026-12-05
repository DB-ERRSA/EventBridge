package com.eventbridge.hg.runtime;

import com.eventbridge.hg.arena.HGArenaDefinitionPaper;
import org.bukkit.Location;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class HGSpawnManager {
    private final Map<UUID, Integer> assignedIndex = new HashMap<>();
    private int nextIndex = 0;

    public Location assignSpawn(HGArenaDefinitionPaper arena, UUID playerId) {
        if (arena == null || arena.playerSpawns == null || arena.playerSpawns.isEmpty()) {
            return null;
        }

        Integer existing = assignedIndex.get(playerId);
        if (existing != null && existing >= 0 && existing < arena.playerSpawns.size()) {
            return arena.playerSpawns.get(existing);
        }

        int index = nextIndex % arena.playerSpawns.size();
        nextIndex++;

        assignedIndex.put(playerId, index);
        return arena.playerSpawns.get(index);
    }

    public void clearAssignments() {
        assignedIndex.clear();
        nextIndex = 0;
    }
}