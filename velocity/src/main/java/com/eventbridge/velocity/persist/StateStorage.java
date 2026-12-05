package com.eventbridge.velocity.persist;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class StateStorage {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path file;
    private final Logger logger;

    public StateStorage(Path dataDir, Logger logger) {
        this.file = dataDir.resolve("eventbridge-state.json");
        this.logger = logger;
    }

    public PersistedState load() {
        if (!Files.exists(file)) return null;

        try {
            String json = Files.readString(file, StandardCharsets.UTF_8);
            return GSON.fromJson(json, PersistedState.class);
        } catch (Exception ex) {
            logger.warn("Failed to load {}", file, ex);
            return null;
        }
    }

    public void save(PersistedState state) {
        try {
            Files.createDirectories(file.getParent());
            String json = GSON.toJson(state);
            Files.writeString(file, json, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            logger.warn("Failed to save {}", file, ex);
        }
    }
}
