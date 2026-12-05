package com.eventbridge.api;

import java.util.List;

/** A single EventBridge create-event wizard input. */
public record AddonField(String key, String label, Type type, boolean required,
                         List<String> choices, String defaultValue, String help) {
    public enum Type { TEXT, INT, BOOL, CHOICE }
}
