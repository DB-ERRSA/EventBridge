package com.eventbridge.velocity.event;

import com.eventbridge.common.model.EventDefinition;
import com.eventbridge.common.model.WizardField;

import java.util.List;
import java.util.Map;

public interface GameProvider {
    String key();
    String displayName();
    List<WizardField> fields();

    ValidationResult validate(Map<String, String> params);
    StartResult start(EventDefinition def);
    StopResult stop(EventDefinition def);
}