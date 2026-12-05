package com.eventbridge.paper;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public final class EventBridgeConfirmKickHolder implements InventoryHolder {
    public final String server;
    public final String mode; // "TO_HUB" etc

    public EventBridgeConfirmKickHolder(String server, String mode) {
        this.server = server;
        this.mode = mode;
    }

    @Override
    public Inventory getInventory() {
        return null; // fine; Bukkit doesn't require it if you never call holder.getInventory()
    }
}