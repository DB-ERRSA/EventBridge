package com.eventbridge.common.model;

import java.util.List;

public final class StateSnapshot {
    public List<ServerInfo> servers;
    /** Velocity authoritative navigation configuration, serialized YAML. */
    public String navigationYaml;

    public StateSnapshot() {}
    public StateSnapshot(List<ServerInfo> servers) {
        this.servers = servers;
    }
}
