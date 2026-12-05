package com.eventbridge.velocity.event.providers;

import com.eventbridge.common.model.EventDefinition;
import com.eventbridge.common.model.WizardField;
import com.eventbridge.common.model.WizardFieldType;
import com.eventbridge.velocity.event.GameProvider;
import com.eventbridge.velocity.event.StartResult;
import com.eventbridge.velocity.event.StopResult;
import com.eventbridge.velocity.event.ValidationResult;

import java.util.List;
import java.util.Map;

public final class ParkourProvider implements GameProvider {
    @Override
    public String key() { return "PARKOUR"; }

    @Override
    public String displayName() { return "Parkour"; }

    @Override
    public List<WizardField> fields() {
        return List.of(
                new WizardField("courseName", "Course Name", WizardFieldType.TEXT, false, null, "", "Optional course/map label")
        );
    }

    @Override
    public ValidationResult validate(Map<String, String> params) {
        return ValidationResult.ok();
    }

    @Override
    public StartResult start(EventDefinition def) {
        return StartResult.ok();
    }

    @Override
    public StopResult stop(EventDefinition def) {
        return StopResult.ok();
    }
}