package com.eventbridge.paper;

import com.eventbridge.common.net.payload.GameProviderDescriptor;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public final class EventWizardParamsHolder implements InventoryHolder {
    public final EventWizardSession session;
    public final GameProviderDescriptor provider;

    public EventWizardParamsHolder(EventWizardSession session, GameProviderDescriptor provider) {
        this.session = session;
        this.provider = provider;
    }

    @Override
    public Inventory getInventory() {
        return null;
    }
}