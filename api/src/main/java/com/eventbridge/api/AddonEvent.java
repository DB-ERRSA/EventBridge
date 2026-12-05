package com.eventbridge.api;

import java.util.Map;

/** Immutable snapshot supplied to an add-on at match start/stop. */
public record AddonEvent(String id, String name, String serverName, String gameType,
                         String description, long startEpochMillis, Long endEpochMillis,
                         Map<String, String> params) { }
