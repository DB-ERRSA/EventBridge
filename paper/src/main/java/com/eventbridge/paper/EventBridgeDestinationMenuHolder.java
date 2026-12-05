package com.eventbridge.paper;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public final class EventBridgeDestinationMenuHolder implements InventoryHolder {
    public final String server;
    public final String displayName;
    public final boolean adminMode;
    private final java.util.Map<String, Integer> selections = new java.util.HashMap<>();
    public int selection(String id) { return selections.getOrDefault(id.toLowerCase(java.util.Locale.ROOT), 0); }
    public static java.util.List<Integer> actions(boolean alwaysPublic) {
        return alwaysPublic ? java.util.List.of(0) : java.util.List.of(0, 1, 2);
    }
    public int selectedAction(String id, boolean alwaysPublic) {
        java.util.List<Integer> actions = actions(alwaysPublic);
        return actions.get(Math.floorMod(selection(id), actions.size()));
    }
    public void advance(String id, boolean alwaysPublic) {
        selections.put(id.toLowerCase(java.util.Locale.ROOT), (selection(id) + 1) % actions(alwaysPublic).size());
    }

    public EventBridgeDestinationMenuHolder(String server, String displayName) {
        this(server, displayName, false);
    }

    public EventBridgeDestinationMenuHolder(String server, String displayName, boolean adminMode) {
        this.server = server;
        this.displayName = displayName;
        this.adminMode = adminMode;
    }

    @Override
    public Inventory getInventory() {
        return null;
    }
}
