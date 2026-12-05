package com.eventbridge.api;

/** Public binary API implemented by the EventBridge Velocity plugin. */
public interface EventBridgeApi {
    int API_VERSION = 1;
    int apiVersion();

    /**
     * Registers one standalone game type. Call from your add-on's ProxyInitializeEvent,
     * with a Velocity @Dependency(id="eventbridge") on your plugin.
     * Throws IllegalArgumentException if the key is invalid/duplicate or plugin ID is not loaded.
     */
    void registerAddon(String ownerPluginId, GameAddon addon);

    /** Remove registrations from a disabled plugin; never overwrites built-ins. */
    boolean unregisterAddon(String ownerPluginId, String gameKey);
}
