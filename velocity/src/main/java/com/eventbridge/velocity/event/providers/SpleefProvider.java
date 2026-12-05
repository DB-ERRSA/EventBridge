package com.eventbridge.velocity.event.providers;

import com.eventbridge.common.model.EventDefinition;
import com.eventbridge.common.model.WizardField;
import com.eventbridge.common.model.WizardFieldType;
import com.eventbridge.velocity.event.GameProvider;
import com.eventbridge.velocity.event.StartResult;
import com.eventbridge.velocity.event.StopResult;
import com.eventbridge.velocity.event.ValidationResult;
import com.eventbridge.velocity.event.spleef.SpleefArenaConfig;
import com.eventbridge.velocity.event.spleef.SpleefParams;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;

import java.util.List;
import java.util.Map;

public final class SpleefProvider implements GameProvider {

    private final ProxyServer proxy;
    private final MinecraftChannelIdentifier channel;

    public SpleefProvider(ProxyServer proxy, MinecraftChannelIdentifier channel) {
        this.proxy = proxy;
        this.channel = channel;
    }

    @Override
    public List<WizardField> fields() {

        List<String> arenas = SpleefArenaConfig.arenaIdsForServer("events");
        String defaultArena = arenas.isEmpty() ? "spleef" : arenas.get(0);
        return List.of(
                new WizardField(
                        "arenaId",
                        "Arena",
                        WizardFieldType.CHOICE,
                        true,
                        List.of("spleef"),
                        "spleef",
                        "Select the Spleef arena"
                ),
                new WizardField(
                        "minPlayers",
                        "Minimum Players",
                        WizardFieldType.INT,
                        false,
                        null,
                        "2",
                        "Minimum players required to start"
                ),
                new WizardField(
                        "maxPlayers",
                        "Maximum Players",
                        WizardFieldType.INT,
                        false,
                        null,
                        "16",
                        "Maximum players allowed"
                ),
                new WizardField(
                        "countdownSeconds",
                        "Start Countdown",
                        WizardFieldType.INT,
                        false,
                        null,
                        "10",
                        "Countdown before players can move"
                ),
                new WizardField(
                        "deathY",
                        "Death Y Level",
                        WizardFieldType.INT,
                        false,
                        null,
                        "-59",
                        "Players are eliminated at or below this Y level"
                )
        );
    }

    @Override
    public String displayName() {
        return "Spleef";
    }

    @Override
    public String key() {
        return "SPLEEF";
    }


    @Override
    public ValidationResult validate(Map<String, String> params) {
        SpleefParams p = SpleefParams.from(params);

        if (p.arenaId == null || p.arenaId.isBlank()) {
            return ValidationResult.fail("Arena is required.");
        }

        if (p.minPlayers < 2) {
            return ValidationResult.fail("Spleef requires at least 2 players.");
        }

        if (p.maxPlayers < p.minPlayers) {
            return ValidationResult.fail("Max players must be greater than or equal to min players.");
        }

        if (p.countdownSeconds < 1) {
            return ValidationResult.fail("Countdown must be at least 1 second.");
        }

        return ValidationResult.ok();
    }

    @Override
    public StartResult start(EventDefinition def) {
        if (def == null) {
            return StartResult.fail("Event definition was null.");
        }

        if (def.params == null) {
            return StartResult.fail("Spleef params were missing.");
        }

        SpleefParams params = SpleefParams.from(def.params);

        if (def.signedUpPlayers == null || def.signedUpPlayers.size() < params.minPlayers) {
            return StartResult.fail("Not enough players signed up for Spleef.");
        }

        if (def.signedUpPlayers.size() > params.maxPlayers) {
            return StartResult.fail("Too many players signed up for Spleef.");
        }

        def.params.put("arenaId", params.arenaId);
        def.params.put("minPlayers", String.valueOf(params.minPlayers));
        def.params.put("maxPlayers", String.valueOf(params.maxPlayers));
        def.params.put("countdownSeconds", String.valueOf(params.countdownSeconds));
        def.params.put("deathY", String.valueOf(params.deathY));

        return StartResult.ok();
    }

    @Override
    public StopResult stop(EventDefinition def) {
        return StopResult.ok();
    }
}