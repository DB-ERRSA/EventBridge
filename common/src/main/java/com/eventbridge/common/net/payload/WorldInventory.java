package com.eventbridge.common.net.payload;

import java.util.ArrayList;
import java.util.List;

/** Backend loaded worlds, sent over an authenticated Velocity server connection. */
public final class WorldInventory {
    public List<String> worlds = new ArrayList<>();
    public WorldInventory() {}
}
