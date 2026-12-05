package com.eventbridge.velocity.event;

import com.eventbridge.common.model.EventDefinition;
import com.eventbridge.common.model.EventStatus;
import com.eventbridge.common.model.EventSummary;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class EventStore {
    private final Map<String, EventDefinition> byId = new ConcurrentHashMap<>();
    private final Map<String, String> runningByServer = new ConcurrentHashMap<>();
    private final Map<String, EventPolicyOverride> policyOverridesByServer = new ConcurrentHashMap<>();

    public java.util.List<EventPolicyOverride> policyOverrides() {
        return new java.util.ArrayList<>(policyOverridesByServer.values());
    }

    public void put(EventDefinition def) {
        if (def == null || def.id == null || def.id.isBlank()) return;
        byId.put(def.id, def);

        if (def.status == EventStatus.RUNNING && def.serverName != null) {
            runningByServer.put(def.serverName.toLowerCase(), def.id);
        }
    }

    public EventDefinition get(String id) {
        return byId.get(id);
    }

    public List<EventDefinition> all() {
        return new ArrayList<>(byId.values());
    }

    public List<EventDefinition> sortedAll() {
        List<EventDefinition> copy = all();
        copy.sort(Comparator.comparingLong(e -> e.startEpochMillis));
        return copy;
    }

    public EventSummary activeForServer(String serverName) {
        if (serverName == null) return null;

        String id = runningByServer.get(serverName.toLowerCase());
        if (id == null) return null;

        EventDefinition def = byId.get(id);
        if (def == null) return null;
        if (!def.publishToPlayers) return null;

        return toSummary(def);
    }

    public EventDefinition runningDefinitionForServer(String serverName) {
        if (serverName == null) return null;

        String id = runningByServer.get(serverName.toLowerCase());
        if (id == null) return null;

        return byId.get(id);
    }

    public boolean hasRunningOnServer(String serverName) {
        if (serverName == null) return false;
        return runningByServer.containsKey(serverName.toLowerCase());
    }

    public void markRunning(EventDefinition def) {
        if (def == null || def.serverName == null) return;
        def.status = EventStatus.RUNNING;
        byId.put(def.id, def);
        runningByServer.put(def.serverName.toLowerCase(), def.id);
    }

    public void markEnded(EventDefinition def) {
        if (def == null) return;
        def.status = EventStatus.ENDED;
        byId.put(def.id, def);
        if (def.serverName != null) {
            runningByServer.remove(def.serverName.toLowerCase(), def.id);
        }
    }

    public EventSummary nextUpcomingForServer(String serverName) {
        if (serverName == null) return null;

        return sortedAll().stream()
                .filter(e -> e != null)
                .filter(e -> serverName.equalsIgnoreCase(e.serverName))
                .filter(e -> e.publishToPlayers)
                .filter(e -> e.status == EventStatus.SCHEDULED || e.status == EventStatus.PAUSED)
                .sorted(java.util.Comparator.comparingLong(e -> e.startEpochMillis))
                .map(EventStore::toSummary)
                .findFirst()
                .orElse(null);
    }


    public void putPolicyOverride(EventPolicyOverride override) {
        if (override == null || override.serverName == null || override.serverName.isBlank()) return;
        policyOverridesByServer.put(override.serverName.toLowerCase(), override);
    }

    public EventPolicyOverride getPolicyOverrideForServer(String serverName) {
        if (serverName == null) return null;
        return policyOverridesByServer.get(serverName.toLowerCase());
    }

    public void clearPolicyOverrideForServer(String serverName) {
        if (serverName == null) return;
        policyOverridesByServer.remove(serverName.toLowerCase());
    }

    public boolean isPolicyOverrideOwnedBy(String serverName, String eventId) {
        if (serverName == null || eventId == null) return false;
        EventPolicyOverride ov = policyOverridesByServer.get(serverName.toLowerCase());
        return ov != null && eventId.equals(ov.eventId);
    }

    public void markCancelled(EventDefinition def) {
        if (def == null) return;
        def.status = EventStatus.CANCELLED;
        byId.put(def.id, def);
        if (def.serverName != null) {
            runningByServer.remove(def.serverName.toLowerCase(), def.id);
        }
    }

    public List<EventSummary> runningPublished() {
        return sortedAll().stream()
                .filter(e -> e != null && e.publishToPlayers && e.status == EventStatus.RUNNING)
                .map(EventStore::toSummary)
                .toList();
    }

    public List<EventSummary> upcomingPublished() {
        return sortedAll().stream()
                .filter(e -> e != null && e.publishToPlayers
                        && (e.status == EventStatus.SCHEDULED || e.status == EventStatus.PAUSED))
                .map(EventStore::toSummary)
                .toList();
    }

    public List<EventSummary> runningAll() {
        return sortedAll().stream()
                .filter(e -> e != null && e.status == EventStatus.RUNNING)
                .map(EventStore::toSummary)
                .toList();
    }

    public List<EventSummary> upcomingAll() {
        return sortedAll().stream()
                .filter(e -> e != null
                        && (e.status == EventStatus.SCHEDULED || e.status == EventStatus.PAUSED))
                .map(EventStore::toSummary)
                .toList();
    }

    public static EventSummary toSummary(EventDefinition def) {
        return new EventSummary(
                def.id,
                def.name,
                def.serverName,
                def.gameType,
                def.startEpochMillis,
                def.endEpochMillis,
                def.status,
                def.description,
                def.signupEnabled,
                def.signupCap,
                def.signedUpPlayers == null ? 0 : def.signedUpPlayers.size()
        );
    }

    public void markPaused(EventDefinition def) {
        if (def == null) return;
        def.status = EventStatus.PAUSED;
        byId.put(def.id, def);
        if (def.serverName != null) {
            runningByServer.remove(def.serverName.toLowerCase(), def.id);
        }
    }
}
