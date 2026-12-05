package com.eventbridge.common.net.payload;

import com.eventbridge.common.model.WizardField;

import java.util.List;

public final class GameProviderDescriptor {
    public String key;
    public String displayName;
    public List<WizardField> fields;

    public GameProviderDescriptor() {}

    public GameProviderDescriptor(String key, String displayName, List<WizardField> fields) {
        this.key = key;
        this.displayName = displayName;
        this.fields = fields;
    }
}