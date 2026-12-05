package com.eventbridge.common.net;

import com.google.gson.Gson;
import com.google.gson.JsonElement;

import java.nio.charset.StandardCharsets;

public final class Codec {

    private static final Gson GSON = new Gson();

    private Codec() {}

    // ===== OUTGOING (typed) =====
    public static byte[] encode(int version, String type, Object payload) {
        JsonElement payloadJson = (payload == null) ? null : GSON.toJsonTree(payload);
        Envelope env = new Envelope(version, type, payloadJson);
        return encode(env);
    }

    // ===== OUTGOING (envelope) =====
    public static byte[] encode(Envelope env) {
        String json = GSON.toJson(env);
        return json.getBytes(StandardCharsets.UTF_8);
    }

    // ===== INCOMING =====
    public static Envelope decode(byte[] data) {
        String json = new String(data, StandardCharsets.UTF_8);
        return GSON.fromJson(json, Envelope.class);
    }

    // ===== PAYLOAD DECODING =====
    public static <T> T decodePayload(Envelope env, Class<T> clazz) {
        if (env == null || env.payload == null) return null;
        return GSON.fromJson(env.payload, clazz);
    }
}
