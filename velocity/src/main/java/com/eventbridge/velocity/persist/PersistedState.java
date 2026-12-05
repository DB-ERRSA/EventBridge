package com.eventbridge.velocity.persist;

import com.eventbridge.common.net.payload.NewsletterContent;
import java.util.List;
import java.util.Map;

public final class PersistedState {
    public Map<String, PersistedPolicy> policies;
    public List<PersistedScheduledAction> scheduled;
    public List<PersistedEventDefinition> events;
    public java.util.List<PersistedEventPolicyOverride> eventPolicyOverrides;
    public List<NewsletterContent> newsletters;
    public Map<String, List<String>> newsletterReadByPlayer;

    public PersistedState() {}
}
