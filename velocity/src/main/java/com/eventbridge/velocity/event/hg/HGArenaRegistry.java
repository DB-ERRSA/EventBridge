package com.eventbridge.velocity.event.hg;

import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.yaml.YamlConfigurationLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class HGArenaRegistry {

    private final Map<String, HGArenaDefinition> arenasById = new ConcurrentHashMap<>();

    public HGArenaRegistry() {
    }

    public void loadFromConfig(Path file) {
        arenasById.clear();

        try {
            if (!Files.exists(file)) {
                Files.createDirectories(file.getParent());

                Files.writeString(file, """
servers:
  events:
    arenas:
      test_arena:
        displayName: Test Arena
        enabled: true
        minPlayers: 2
        maxPlayers: 24
""");
            }

            ConfigurationNode root = YamlConfigurationLoader.builder()
                    .path(file)
                    .build()
                    .load();

            ConfigurationNode servers = root.node("servers");

            for (Map.Entry<Object, ? extends ConfigurationNode> serverEntry : servers.childrenMap().entrySet()) {

                String serverName = String.valueOf(serverEntry.getKey());

                ConfigurationNode arenasNode =
                        serverEntry.getValue().node("arenas");

                for (Map.Entry<Object, ? extends ConfigurationNode> arenaEntry
                        : arenasNode.childrenMap().entrySet()) {

                    String arenaId =
                            String.valueOf(arenaEntry.getKey());

                    ConfigurationNode node =
                            arenaEntry.getValue();

                    register(new HGArenaDefinition(
                            arenaId,
                            node.node("displayName").getString(arenaId),
                            serverName,
                            node.node("enabled").getBoolean(true),
                            node.node("minPlayers").getInt(2),
                            node.node("maxPlayers").getInt(24)
                    ));
                }
            }

        } catch (Exception ex) {
            throw new RuntimeException(
                    "Failed to load hunger-games.yml",
                    ex
            );
        }
    }

    public void register(HGArenaDefinition arena) {
        if (arena == null || isBlank(arena.id)) return;

        arenasById.put(
                arena.id.toLowerCase(),
                arena
        );
    }

    public HGArenaDefinition get(String id) {
        if (isBlank(id)) return null;

        return arenasById.get(id.toLowerCase());
    }

    public boolean exists(String id) {
        return get(id) != null;
    }

    public Collection<HGArenaDefinition> all() {
        return arenasById.values();
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}