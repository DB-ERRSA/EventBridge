package com.eventbridge.velocity.event.hg;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class HGRulesetRegistry {
    private final Map<String, HGRuleset> rulesetsById = new ConcurrentHashMap<>();

    public HGRulesetRegistry() {
        register(new HGRuleset(
                "standard",
                "Standard",
                10,
                15,
                true,
                120,
                true,
                600,
                2,
                24,
                "standard"
        ));

        register(new HGRuleset(
                "high_loot",
                "High Loot",
                10,
                20,
                true,
                120,
                true,
                600,
                4,
                24,
                "high_loot"
        ));

        register(new HGRuleset(
                "bow_duel",
                "Bow Duel",
                10,
                10,
                true,
                30,
                true,
                300,
                2,
                12,
                "bow_duel"
        ));

        register(new HGRuleset(
                "op",
                "OP Hunger Games",
                5,
                5,
                true,
                60,
                true,
                180,
                2,
                24,
                "op"
        ));

        register(new HGRuleset(
                "survivalist",
                "Survivalist",
                15,
                30,
                false,
                0,
                true,
                900,
                2,
                24,
                "survivalist"
        ));
    }

    public void register(HGRuleset ruleset) {
        if (ruleset == null || isBlank(ruleset.id)) return;
        rulesetsById.put(ruleset.id.toLowerCase(), ruleset);
    }

    public HGRuleset get(String id) {
        if (isBlank(id)) return null;
        return rulesetsById.get(id.toLowerCase());
    }

    public boolean exists(String id) {
        return get(id) != null;
    }

    public Collection<HGRuleset> all() {
        return rulesetsById.values();
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}