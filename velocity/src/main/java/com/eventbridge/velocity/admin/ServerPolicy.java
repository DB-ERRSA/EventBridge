package com.eventbridge.velocity.admin;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ServerPolicy {
    /** Admin intent: should this server accept general joins? */
    public volatile boolean open = true;

    /** If enabled, server requires whitelist (unless bypass / server access permission). */
    public volatile boolean whitelistEnabled = false;

    /** Optional per-server bypass list (in addition to perms). */
    public final Set<UUID> bypass = ConcurrentHashMap.newKeySet();

    /** Players allowed when whitelistEnabled=true. */
    public final Set<UUID> whitelist = ConcurrentHashMap.newKeySet();

    /** Per-destination open/closed overrides. Missing entry means use the Paper config default. */
    public final Map<String, Boolean> destinationOpenOverrides = new ConcurrentHashMap<>();

    /** Per-destination whitelist on/off. Missing entry means disabled. */
    public final Map<String, Boolean> destinationWhitelistEnabled = new ConcurrentHashMap<>();

    /** Per-destination manual UUID whitelists. */
    public final Map<String, Set<UUID>> destinationWhitelists = new ConcurrentHashMap<>();

    public Set<UUID> destinationWhitelist(String destinationId) {
        return destinationWhitelists.computeIfAbsent(
                destinationId.toLowerCase(java.util.Locale.ROOT),
                ignored -> ConcurrentHashMap.newKeySet()
        );
    }
}
