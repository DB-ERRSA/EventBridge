package com.eventbridge.velocity.event;

import com.eventbridge.api.*;
import com.eventbridge.common.model.EventDefinition;
import com.eventbridge.common.model.WizardField;
import com.eventbridge.common.model.WizardFieldType;

import java.util.List;
import java.util.Map;

/** Converts the stable staff API into EventBridge's internal provider interface. */
public final class AddonProviderAdapter implements GameProvider {
    private final GameAddon addon;

    public AddonProviderAdapter(GameAddon addon) { this.addon=addon; }
    @Override public String key() { return addon.key(); }
    @Override public String displayName() { return addon.displayName(); }
    @Override public List<WizardField> fields() {
        return addon.fields().stream().map(f -> new WizardField(
                f.key(),f.label(),WizardFieldType.valueOf(f.type().name()),f.required(),
                f.choices(),f.defaultValue(),f.help())).toList();
    }
    @Override public ValidationResult validate(Map<String,String> params) {
        try {
            AddonResult result=addon.validate(params == null ? Map.of() : Map.copyOf(params));
            return result != null && result.ok() ? ValidationResult.ok() : ValidationResult.fail(
                    result == null ? "No validation result" : result.message());
        } catch (Exception ex) {return ValidationResult.fail("Add-on validation failed: "+ex.getMessage());}
    }
    private AddonEvent map(EventDefinition def) {
        return new AddonEvent(def.id,def.name,def.serverName,def.gameType,def.description,
                def.startEpochMillis,def.endEpochMillis,
                def.params==null?Map.of():Map.copyOf(def.params));
    }
    @Override public StartResult start(EventDefinition def) {
        try {
            AddonResult result=addon.start(map(def));
            return result != null && result.ok() ? StartResult.ok() : StartResult.fail(
                    result == null ? "No start result" : result.message());
        } catch(Exception ex){return StartResult.fail("Add-on start failed: "+ex.getMessage());}
    }
    @Override public StopResult stop(EventDefinition def) {
        try {
            AddonResult result=addon.stop(map(def));
            return result != null && result.ok() ? StopResult.ok() : StopResult.fail(
                    result == null ? "No stop result" : result.message());
        } catch(Exception ex){return StopResult.fail("Add-on stop failed: "+ex.getMessage());}
    }
}
