package com.eventbridge.api;

import java.util.List;
import java.util.Map;

/** Implement in an independent Velocity add-on plugin; no EventBridge internals are exposed. */
public interface GameAddon {
    /** Stable key, e.g. CAPTURE_THE_FLAG; cannot conflict with an existing game. */
    String key();
    String displayName();
    List<AddonField> fields();
    AddonResult validate(Map<String, String> params);
    /** Called by EventBridge when a published/scheduled event starts. */
    AddonResult start(AddonEvent event);
    /** Called when the event ends/cancels. Must be safe if start never finished. */
    AddonResult stop(AddonEvent event);
}
