package com.eventbridge.paper;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public final class EventDetailsMenuHolder implements InventoryHolder {
    public final String eventId;

    public EventDetailsMenuHolder(String eventId) {
        this.eventId = eventId;
    }

    @Override
    public Inventory getInventory() {
        return null;
    }
}