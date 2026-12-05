package com.eventbridge.common.net.payload;

public final class ReturnLocationSnapshot {
    public String server;
    public String world;
    public double x;
    public double y;
    public double z;
    public float yaw;
    public float pitch;

    public ReturnLocationSnapshot() {}

    public ReturnLocationSnapshot(String server, String world, double x, double y, double z, float yaw, float pitch) {
        this.server = server;
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
    }
}
