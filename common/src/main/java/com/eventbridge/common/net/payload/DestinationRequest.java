package com.eventbridge.common.net.payload;

public final class DestinationRequest {
    public String server;
    public String destinationId;
    public String world;
    /** Velocity-owned per-world admin override. Null means use the destination config default. */
    public Boolean openOverride;
    /** Original player location to restore when leaving the event network. */
    public ReturnLocationSnapshot returnLocation;

    public DestinationRequest() {}

    public DestinationRequest(String server, String destinationId, String world) {
        this.server = server;
        this.destinationId = destinationId;
        this.world = world;
    }
}
