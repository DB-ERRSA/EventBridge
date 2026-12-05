package com.eventbridge.common.model;

import java.util.List;

public final class WizardField {
    public String key;
    public String label;
    public WizardFieldType type;

    public boolean required;
    public List<String> choices;

    public String defaultValue;
    public String help;

    public WizardField() {}

    public WizardField(
            String key,
            String label,
            WizardFieldType type,
            boolean required,
            List<String> choices,
            String defaultValue,
            String help
    ) {
        this.key = key;
        this.label = label;
        this.type = type;
        this.required = required;
        this.choices = choices;
        this.defaultValue = defaultValue;
        this.help = help;
    }
}