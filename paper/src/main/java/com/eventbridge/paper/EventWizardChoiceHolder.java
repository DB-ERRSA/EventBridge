package com.eventbridge.paper;

import com.eventbridge.common.model.WizardField;
import com.eventbridge.common.net.payload.GameProviderDescriptor;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public final class EventWizardChoiceHolder implements InventoryHolder {
    public final GameProviderDescriptor provider;
    public final WizardField field;

    public EventWizardChoiceHolder(GameProviderDescriptor provider, WizardField field) {
        this.provider = provider;
        this.field = field;
    }

    @Override
    public Inventory getInventory() {
        return null;
    }
}