package com.eventbridge.velocity.event;

import com.eventbridge.common.net.payload.GameProviderDescriptor;
import com.eventbridge.velocity.event.providers.McScavengerProvider;
import com.eventbridge.velocity.event.providers.ParkourProvider;
import com.eventbridge.velocity.event.providers.SpleefProvider;
import com.eventbridge.velocity.event.providers.HungerGamesProvider;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class GameProviderRegistry {
    private final Map<String, GameProvider> providers = new ConcurrentHashMap<>();
    private final ProxyServer proxy;
    private final MinecraftChannelIdentifier channel;


    public GameProviderRegistry(ProxyServer proxy, MinecraftChannelIdentifier channel) {
        this.proxy = proxy;
        this.channel = channel;

        register(new McScavengerProvider());
        register(new SpleefProvider(proxy, channel));
        register(new ParkourProvider());
        register(new HungerGamesProvider(proxy, channel));
    }

    public void register(GameProvider provider) {
        if (provider == null || provider.key() == null) return;
        GameProvider previous=providers.putIfAbsent(provider.key().toUpperCase(java.util.Locale.ROOT), provider);
        if(previous!=null)throw new IllegalArgumentException("Event game already registered: " + provider.key());
    }

    public boolean unregister(String key, GameProvider provider) {
        return key != null && providers.remove(key.toUpperCase(java.util.Locale.ROOT),provider);
    }


    public GameProvider get(String key) {
        if (key == null) return null;
        return providers.get(key.toUpperCase());
    }

    public List<GameProviderDescriptor> descriptors() {
        return providers.values().stream()
                .map(p -> new GameProviderDescriptor(p.key(), p.displayName(), p.fields()))
                .sorted((a, b) -> a.displayName.compareToIgnoreCase(b.displayName))
                .toList();
    }
}