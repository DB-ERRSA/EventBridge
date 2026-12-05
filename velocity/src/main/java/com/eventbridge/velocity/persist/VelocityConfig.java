package com.eventbridge.velocity.persist;

import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public final class VelocityConfig {
    private final Path file;
    private Map<String, Object> root = new LinkedHashMap<>();

    public VelocityConfig(Path folder) {
        this.file = folder.resolve("config.yml");
    }

    public void ensureDefaultExists() throws IOException {
        Files.createDirectories(file.getParent());
        if (Files.exists(file)) return;

        String defaultYaml =
                "kick:\n" +
                        "  hub-server: \"survival\"\n";

        try (var w = new OutputStreamWriter(Files.newOutputStream(file, StandardOpenOption.CREATE_NEW), StandardCharsets.UTF_8)) {
            w.write(defaultYaml);
        }
    }

    @SuppressWarnings("unchecked")
    public void load() throws IOException {
        Yaml yaml = new Yaml();
        try (InputStream in = Files.newInputStream(file)) {
            Object obj = yaml.load(in);
            if (obj instanceof Map<?, ?> m) {
                root = (Map<String, Object>) m;
            } else {
                root = new LinkedHashMap<>();
            }
        }
    }

    public String getString(String path, String def) {
        Object v = get(path);
        return (v instanceof String s && !s.isBlank()) ? s : def;
    }

    /** Navigation destinations explicitly configured for public discovery. */
    public Map<String, Object> navigationServers() {
        Object servers=get("navigation.servers");
        if(!(servers instanceof Map<?, ?> m))return Collections.emptyMap();
        Map<String,Object> copy=new LinkedHashMap<>();
        m.forEach((k,v)->copy.put(String.valueOf(k),v));
        return copy;
    }

    public String navigationYaml() {
        Object navigation = get("navigation");
        if (!(navigation instanceof Map<?, ?>)) return "navigation: {}\n";
        java.util.Map<String, Object> bundle = new java.util.LinkedHashMap<>();
        bundle.put("navigation", navigation);
        Object protections = get("protections");
        if (protections instanceof Map<?, ?>) bundle.put("protections", protections);
        return new Yaml().dump(bundle);
    }

    public boolean protectedServer(String server, String operation) {
        return getBoolean("protections.servers." + server + "." + operation, false);
    }

    public boolean protectedWorld(String server, String destination, String operation) {
        return getBoolean("protections.worlds." + server + "." + destination + "." + operation, false);
    }

    /** Enforce a protected world's configured default as well as its persisted override. */
    @SuppressWarnings("unchecked")
    public boolean forceProtectedWorldDefaults() {
        Object serversObj = get("navigation.servers");
        if (!(serversObj instanceof Map<?, ?> servers)) return false;
        boolean changed = false;
        for (var serverEntry : servers.entrySet()) {
            String server = String.valueOf(serverEntry.getKey());
            if (!(serverEntry.getValue() instanceof Map<?, ?> serverMap)) continue;
            Object destinationsObj = serverMap.get("destinations");
            if (!(destinationsObj instanceof Map<?, ?> destinations)) continue;
            for (var destEntry : destinations.entrySet()) {
                String destination = String.valueOf(destEntry.getKey());
                if (!(destEntry.getValue() instanceof Map<?, ?>)) continue;
                Map<String, Object> dest = (Map<String, Object>) destEntry.getValue();
                if (protectedWorld(server, destination, "always-open") && !Boolean.TRUE.equals(dest.get("open"))) {
                    dest.put("open", true);
                    changed = true;
                }
            }
        }
        return changed;
    }

    /** Persist normalized YAML so that rules survive a future restart/reload. */
    public void save() throws IOException {
        try (var writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            new Yaml().dump(root, writer);
        }
    }

    public Map<String, Object> protectedWorlds() {
        Object value = get("protections.worlds");
        if (!(value instanceof Map<?, ?> worlds)) return Collections.emptyMap();
        Map<String, Object> result = new LinkedHashMap<>();
        worlds.forEach((key, val) -> result.put(String.valueOf(key), val));
        return result;
    }

    public boolean getBoolean(String path, boolean fallback) {
        Object value = get(path);
        return value instanceof Boolean b ? b : fallback;
    }

    private Object get(String path) {
        String[] parts = path.split("\\.");
        Object cur = root;
        for (String p : parts) {
            if (!(cur instanceof Map<?, ?> m)) return null;
            cur = m.get(p);
            if (cur == null) return null;
        }
        return cur;
    }
}