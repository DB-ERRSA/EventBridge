package com.eventbridge.common.net.payload;

import java.util.List;

public final class GameProviderListSnapshot {
    public List<GameProviderDescriptor> providers;

    public GameProviderListSnapshot() {}

    public GameProviderListSnapshot(List<GameProviderDescriptor> providers) {
        this.providers = providers;
    }
}
