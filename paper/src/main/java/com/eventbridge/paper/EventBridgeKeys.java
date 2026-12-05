package com.eventbridge.paper;

import org.bukkit.NamespacedKey;

public final class EventBridgeKeys {

    private EventBridgeKeys() {}

    public static final NamespacedKey SERVER_ID =
            new NamespacedKey("eventbridge", "server_id");

    public static final NamespacedKey DESTINATION_ID =
            new NamespacedKey("eventbridge", "destination_id");

    public static final NamespacedKey WORLD_ID =
            new NamespacedKey("eventbridge", "world_id");

    public static final NamespacedKey WORLD_OPEN =
            new NamespacedKey("eventbridge", "world_open");

    public static final NamespacedKey ACTION =
            new NamespacedKey("eventbridge", "action");

    public static final NamespacedKey MENU =
            new NamespacedKey("eventbridge", "menu");

    public static final NamespacedKey TARGET =
            new NamespacedKey("eventbridge", "target"); // player name or uuid

    public static final NamespacedKey PARAM_KEY =
            new NamespacedKey("eventbridge", "param_key");

    public static final NamespacedKey EVENT_ID =
            new NamespacedKey("eventbridge", "event_id");

    public static final NamespacedKey GAME_TYPE =
            new NamespacedKey("eventbridge", "game_type");

    public static final NamespacedKey PARAM_VALUE =
            new NamespacedKey("eventbridge", "param_value");

    public static final NamespacedKey NEWSLETTER_ID =
            new NamespacedKey("eventbridge", "newsletter_id");

}
