package com.eventbridge.velocity.event.spleef;

import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.yaml.YamlConfigurationLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class SpleefArenaConfig {

    private static ConfigurationNode root;

    private SpleefArenaConfig() {}

    public static void load(Path dataDir) {
        try {
            Files.createDirectories(dataDir);

            Path file = dataDir.resolve("spleef.yml");

            if (!Files.exists(file)) {
                Files.writeString(file, """
                        servers:
                          events:
                            arenas:
                              spleef:
                                displayName: Main Spleef Arena
                                enabled: true
                        """);
            }

            root = YamlConfigurationLoader.builder()
                    .path(file)
                    .build()
                    .load();

        } catch (Exception ex) {
            root = null;
        }
    }

    public static List<String> arenaIdsForServer(String serverName) {
        if (root == null || serverName == null || serverName.isBlank()) {
            return List.of("spleef");
        }

        ConfigurationNode arenas = root.node("servers", serverName, "arenas");
        List<String> ids = new ArrayList<>();

        for (Object key : arenas.childrenMap().keySet()) {
            String arenaId = String.valueOf(key);
            boolean enabled = arenas.node(arenaId, "enabled").getBoolean(true);

            if (enabled) {
                ids.add(arenaId);
            }
        }

        if (ids.isEmpty()) {
            ids.add("spleef");
        }

        return ids;
    }
}