package com.eventbridge.velocity.event.providers;

import com.eventbridge.common.model.EventDefinition;
import com.eventbridge.common.model.WizardField;
import com.eventbridge.common.model.WizardFieldType;
import com.eventbridge.velocity.event.GameProvider;
import com.eventbridge.velocity.event.StartResult;
import com.eventbridge.velocity.event.StopResult;
import com.eventbridge.velocity.event.ValidationResult;
import com.eventbridge.velocity.event.hg.*;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;


public final class HungerGamesProvider implements GameProvider {
    private final ProxyServer proxy;
    private final MinecraftChannelIdentifier channel;
    private static final HGMatchManager MATCH_MANAGER = new HGMatchManager();
    private static final HGArenaRegistry ARENA_REGISTRY = new HGArenaRegistry();
    private static final HGRulesetRegistry RULESET_REGISTRY = new HGRulesetRegistry();


    @Override
    public String key() {
        return "HUNGER_GAMES";
    }

    @Override
    public String displayName() {
        return "Hunger Games";
    }

    @Override
    public List<WizardField> fields() {
        List<String> arenas = HgArenaConfig.arenaIdsForServer("events");
        String defaultArena = arenas.isEmpty() ? "test_arena" : arenas.get(0);
        return List.of(
                new WizardField(
                        "arenaId",
                        "Arena",
                        WizardFieldType.CHOICE,
                        true,
                        arenas,
                        defaultArena,
                        "Select the Hunger Games arena"
                ),
                new WizardField(
                        "rulesetId",
                        "Ruleset Preset",
                        WizardFieldType.CHOICE,
                        true,
                        RULESET_REGISTRY.all().stream()
                                .map(r -> r.id)
                                .sorted()
                                .toList(),
                        "standard",
                        "Select a preset. You can still override values after."
                ),
                new WizardField("minPlayers", "Minimum Players", WizardFieldType.INT, false, null, "4", "Minimum players required to begin"),
                new WizardField("maxPlayers", "Maximum Players", WizardFieldType.INT, false, null, "24", "Maximum players allowed"),
                new WizardField("countdownSeconds", "Start Countdown", WizardFieldType.INT, false, null, "15", "Countdown before match release"),
                new WizardField("graceSeconds", "Grace Period", WizardFieldType.INT, false, null, "30", "PvP disabled during grace period"),

                new WizardField(
                        "lootTier",
                        "Loot Layout",
                        WizardFieldType.CHOICE,
                        false,
                        List.of("standard", "high_loot", "bow_duel", "op", "survivalist"),
                        "standard",
                        "Select the loot table layout"
                ),

                new WizardField("chestRefillEnabled", "Chest Refill Enabled", WizardFieldType.BOOL, false, null, "true", "Enable chest refill event"),
                new WizardField("chestRefillDelaySeconds", "Chest Refill Delay", WizardFieldType.INT, false, null, "300", "Seconds after grace period before chests refill"),
                new WizardField("deathmatchEnabled", "Deathmatch Enabled", WizardFieldType.BOOL, false, null, "true", "Enable forced deathmatch phase"),
                new WizardField("deathmatchDelaySeconds", "Deathmatch Delay", WizardFieldType.INT, false, null, "900", "Seconds after grace period before deathmatch begins")
        );
    }

    public static HGMatchManager matchManager() {
        return MATCH_MANAGER;
    }

    @Override
    public ValidationResult validate(Map<String, String> params) {
        List<String> errors = new ArrayList<>();

        String arenaId = get(params, "arenaId");
        String rulesetId = get(params, "rulesetId");

        if (isBlank(arenaId)) {
            errors.add("arenaId is required.");
        }

        if (isBlank(rulesetId)) {
            errors.add("rulesetId is required.");
        }

        validatePositiveInt(params, "minPlayers", errors);
        validatePositiveInt(params, "maxPlayers", errors);
        validateNonNegativeInt(params, "graceSeconds", errors);
        validateNonNegativeInt(params, "countdownSeconds", errors);

        Integer minPlayers = parseIntOrNull(get(params, "minPlayers"));
        Integer maxPlayers = parseIntOrNull(get(params, "maxPlayers"));

        if (minPlayers != null && maxPlayers != null && minPlayers > maxPlayers) {
            errors.add("minPlayers cannot be greater than maxPlayers.");
        }

        if (!isBlank(arenaId)) {
            HGArenaDefinition arena = ARENA_REGISTRY.get(arenaId);
            if (arena == null) {
                errors.add("Unknown arenaId: " + arenaId + ".");
            } else if (!arena.enabled) {
                errors.add("Arena is disabled: " + arenaId + ".");
            } else {
                if (minPlayers != null && minPlayers < arena.minPlayers) {
                    errors.add("minPlayers cannot be lower than arena minimum (" + arena.minPlayers + ").");
                }
                if (maxPlayers != null && maxPlayers > arena.maxPlayers) {
                    errors.add("maxPlayers cannot exceed arena maximum (" + arena.maxPlayers + ").");
                }
            }
        }

        if (!isBlank(rulesetId)) {
            HGRuleset ruleset = RULESET_REGISTRY.get(rulesetId);
            if (ruleset == null) {
                errors.add("Unknown rulesetId: " + rulesetId + ".");
            }
        }

        return errors.isEmpty()
                ? ValidationResult.ok()
                : ValidationResult.fail(String.join(" ", errors));
    }

    public HungerGamesProvider(ProxyServer proxy, MinecraftChannelIdentifier channel) {
        this.proxy = proxy;
        this.channel = channel;
    }

    @Override
    public StartResult start(EventDefinition def) {
        if (def == null) {
            return StartResult.fail("Event definition was null.");
        }

        HungerGamesParams params = HungerGamesParams.from(def.params);

        HGRuleset ruleset = RULESET_REGISTRY.get(params.rulesetId);
        if (ruleset == null) {
            return StartResult.fail("Ruleset no longer exists: " + params.rulesetId);
        }

        applyRulesetDefaults(def.params, ruleset);

        ValidationResult vr = validate(def.params);
        if (!vr.ok) {
            return StartResult.fail(vr.message);
        }

        params = HungerGamesParams.from(def.params);

        HGArenaDefinition arena = ARENA_REGISTRY.get(params.arenaId);
        if (arena == null) {
            return StartResult.fail("Arena no longer exists: " + params.arenaId);
        }

        return MATCH_MANAGER.startMatch(def, params);
    }

    public static void loadHgConfig(Path dataDir) {
        ARENA_REGISTRY.loadFromConfig(dataDir.resolve("hunger-games.yml"));
    }

    private static void applyRulesetDefaults(
            Map<String, String> params,
            HGRuleset ruleset
    ) {
        if (params == null || ruleset == null) return;

        params.putIfAbsent("countdownSeconds",
                String.valueOf(ruleset.startCountdownSeconds));

        params.put("graceSeconds",
                String.valueOf(ruleset.gracePeriodSeconds));

        params.put("chestRefillEnabled",
                String.valueOf(ruleset.chestRefillEnabled));

        params.put("chestRefillDelaySeconds",
                String.valueOf(ruleset.chestRefillDelaySeconds));

        params.put("deathmatchEnabled",
                String.valueOf(ruleset.deathmatchEnabled));

        params.put("deathmatchDelaySeconds",
                String.valueOf(ruleset.deathmatchDelaySeconds));

        params.put("minPlayers",
                String.valueOf(ruleset.minPlayersToStart));

        params.put("maxPlayers",
                String.valueOf(ruleset.maxPlayers));

        params.put(
                "lootTier",
                ruleset.lootTier == null || ruleset.lootTier.isBlank()
                        ? "standard"
                        : ruleset.lootTier
        );
    }
    @Override
    public StopResult stop(EventDefinition def) {
        if (def == null) {
            return StopResult.fail("Event definition was null.");
        }
        return MATCH_MANAGER.stopMatch(def);
    }

    private static String get(Map<String, String> params, String key) {
        if (params == null || key == null) return null;
        return params.get(key);
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private static Integer parseIntOrNull(String value) {
        if (isBlank(value)) return null;
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static void validatePositiveInt(Map<String, String> params, String key, List<String> errors) {
        String value = get(params, key);
        if (isBlank(value)) return;
        try {
            int parsed = Integer.parseInt(value.trim());
            if (parsed <= 0) errors.add(key + " must be greater than 0.");
        } catch (NumberFormatException ex) {
            errors.add(key + " must be a valid integer.");
        }
    }

    private static void validateNonNegativeInt(Map<String, String> params, String key, List<String> errors) {
        String value = get(params, key);
        if (isBlank(value)) return;
        try {
            int parsed = Integer.parseInt(value.trim());
            if (parsed < 0) errors.add(key + " must be 0 or greater.");
        } catch (NumberFormatException ex) {
            errors.add(key + " must be a valid integer.");
        }
    }
}