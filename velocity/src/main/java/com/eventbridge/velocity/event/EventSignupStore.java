package com.eventbridge.velocity.event;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class EventSignupStore {

    private final Map<String, Set<UUID>> signups = new ConcurrentHashMap<>();

    public Set<UUID> getSignedUp(String eventId) {
        return signups.getOrDefault(eventId, Collections.emptySet());
    }

    public boolean isSignedUp(String eventId, UUID uuid) {
        return getSignedUp(eventId).contains(uuid);
    }

    public int count(String eventId) {
        return getSignedUp(eventId).size();
    }

    public void signup(String eventId, UUID uuid) {
        signups.computeIfAbsent(eventId, k -> ConcurrentHashMap.newKeySet()).add(uuid);
    }

    public void leave(String eventId, UUID uuid) {
        Set<UUID> set = signups.get(eventId);
        if (set != null) set.remove(uuid);
    }
}