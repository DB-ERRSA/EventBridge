package com.eventbridge.velocity.admin;

import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.server.RegisteredServer;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class PolicyRegistry {
    private final Map<String, ServerPolicy> policies = new ConcurrentHashMap<>();

    public static String norm(String s) {
        return (s == null) ? "" : s.trim().toLowerCase(Locale.ROOT);
    }

    /** Case-insensitive resolve to a real RegisteredServer if it exists. */
    public static Optional<RegisteredServer> resolveServer(ProxyServer proxy, String input) {
        if (proxy == null || input == null) return Optional.empty();
        String raw = input.trim();
        if (raw.isEmpty()) return Optional.empty();

        // exact lookup first
        Optional<RegisteredServer> exact = proxy.getServer(raw);
        if (exact.isPresent()) return exact;

        // case-insensitive match
        return proxy.getAllServers().stream()
                .filter(rs -> rs.getServerInfo().getName().equalsIgnoreCase(raw))
                .findFirst();
    }

    /**
     * Key = normalized canonical server name when possible (Velocity RegisteredServer name).
     * Fallback = normalized input (still consistent).
     */
    public String resolveKey(ProxyServer proxy, String input) {
        return resolveServer(proxy, input)
                .map(rs -> norm(rs.getServerInfo().getName()))
                .orElse(norm(input));
    }

    public ServerPolicy getByKey(String key) {
        String k = norm(key);
        if (k.isEmpty()) return new ServerPolicy(); // or throw
        return policies.computeIfAbsent(k, __ -> new ServerPolicy());
    }

    /** Back-compat: treat serverName as a key-ish input (still normalized). */
    public ServerPolicy get(String serverName) {
        return getByKey(serverName);
    }

    public Map<String, ServerPolicy> snapshot() {
        return Map.copyOf(policies);
    }
}