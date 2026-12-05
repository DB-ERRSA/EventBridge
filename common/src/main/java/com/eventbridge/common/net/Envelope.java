package com.eventbridge.common.net;

import com.google.gson.JsonElement;

public final class Envelope {
    public int v;
    public String type;
    public JsonElement payload;

    public Envelope() {}

    public Envelope(int v, String type, JsonElement payload) {
        this.v = v;
        this.type = type;
        this.payload = payload;
    }
}

