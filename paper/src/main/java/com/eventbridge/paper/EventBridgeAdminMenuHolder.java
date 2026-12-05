package com.eventbridge.paper;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public final class EventBridgeAdminMenuHolder implements InventoryHolder {
    private final java.util.Map<String, Integer> selections = new java.util.HashMap<>();
    public int selection(String server) { return selections.getOrDefault(server.toLowerCase(java.util.Locale.ROOT), 0); }
    public static java.util.List<Integer> actions(String server, String hubServer, boolean alwaysPublic) {
        java.util.List<Integer> actions = new java.util.ArrayList<>(java.util.List.of(0, 1, 2));
        if (!alwaysPublic) actions.add(3); // no whitelist management on permanently public servers
        if (hubServer == null || !hubServer.equalsIgnoreCase(server)) actions.add(4); // no kicking to itself
        return actions;
    }
    public int selectedAction(String server, String hubServer, boolean alwaysPublic) {
        java.util.List<Integer> actions = actions(server, hubServer, alwaysPublic);
        return actions.get(Math.floorMod(selection(server), actions.size()));
    }
    public void advance(String server, String hubServer, boolean alwaysPublic) {
        String key = server.toLowerCase(java.util.Locale.ROOT);
        selections.put(key, (selection(server) + 1) % actions(server, hubServer, alwaysPublic).size());
    }
    @Override
    public Inventory getInventory() {
        return null; // Bukkit ignores this for custom holders
    }
}
