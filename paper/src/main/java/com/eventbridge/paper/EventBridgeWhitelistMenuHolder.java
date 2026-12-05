package com.eventbridge.paper;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public final class EventBridgeWhitelistMenuHolder implements InventoryHolder {
    public final String server;
    public final String destinationId;

    public EventBridgeWhitelistMenuHolder(String server) { this(server, null); }
    public EventBridgeWhitelistMenuHolder(String server, String destinationId) {
        this.server = server;
        this.destinationId = destinationId;
    }

    @Override
    public Inventory getInventory() { return null; }
}
