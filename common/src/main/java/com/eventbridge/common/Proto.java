package com.eventbridge.common;

public final class Proto {
    private Proto() {}

    public static final String CHANNEL = "eventbridge:main";
    public static final int PROTOCOL_VERSION = 1;

    // ===== Player-facing =====
    public static final String STATE_REQUEST   = "STATE_REQUEST";
    public static final String STATE_SNAPSHOT  = "STATE_SNAPSHOT";
    public static final String CONNECT_REQUEST = "CONNECT_REQUEST";
    public static final String DESTINATION_REQUEST = "DESTINATION_REQUEST";
    public static final String DESTINATION_TELEPORT = "DESTINATION_TELEPORT";
    public static final String RETURN_LOCATION_CAPTURE_REQUEST = "RETURN_LOCATION_CAPTURE_REQUEST";
    public static final String RETURN_LOCATION_SNAPSHOT = "RETURN_LOCATION_SNAPSHOT";
    public static final String RETURN_LOCATION_APPLY = "RETURN_LOCATION_APPLY";

    // ===== Admin panel =====
    public static final String ADMIN_PANEL_REQUEST = "ADMIN_PANEL_REQUEST";
    public static final String ADMIN_POLICY_SET    = "ADMIN_POLICY_SET";
    public static final String ADMIN_KICK_REQUEST  = "ADMIN_KICK_REQUEST";
    public static final String ADMIN_WHITELIST_SET = "ADMIN_WHITELIST_SET";
    public static final String ADMIN_WORLD_POLICY_SET = "ADMIN_WORLD_POLICY_SET";
    public static final String AUDIT_SNAPSHOT      = "AUDIT_SNAPSHOT";

    // ===== Scheduling =====
    public static final String SCHEDULE_CREATE_REQUEST = "SCHEDULE_CREATE_REQUEST";
    public static final String SCHEDULE_DELETE_REQUEST = "SCHEDULE_DELETE_REQUEST";
    public static final String SCHEDULE_SNAPSHOT       = "SCHEDULE_SNAPSHOT";

    // ===== Generic response =====
    public static final String ACTION_RESULT = "ACTION_RESULT";
    public static final String ADMIN_ACTION_RESULT = "ADMIN_ACTION_RESULT";

    public static final String BACKEND_STATUS = "BACKEND_STATUS";
    public static final String WORLD_INVENTORY = "WORLD_INVENTORY";

    // ===== Whitelist membership =====
    public static final String ADMIN_WHITELIST_MODIFY_REQUEST = "ADMIN_WHITELIST_MODIFY_REQUEST";


    public static final String ADMIN_WHITELIST_LIST_REQUEST = "ADMIN_WHITELIST_LIST_REQUEST";
    public static final String ADMIN_WHITELIST_LIST_SNAPSHOT = "ADMIN_WHITELIST_LIST_SNAPSHOT";

    // ===== Events =====
    public static final String EVENT_CALENDAR_REQUEST         = "EVENT_CALENDAR_REQUEST";
    public static final String EVENT_CALENDAR_SNAPSHOT        = "EVENT_CALENDAR_SNAPSHOT";

    public static final String EVENT_CREATE_REQUEST           = "EVENT_CREATE_REQUEST";
    public static final String EVENT_START_REQUEST            = "EVENT_START_REQUEST";
    public static final String EVENT_STOP_REQUEST             = "EVENT_STOP_REQUEST";
    public static final String EVENT_CANCEL_REQUEST           = "EVENT_CANCEL_REQUEST";

    public static final String GAME_PROVIDER_LIST_REQUEST     = "GAME_PROVIDER_LIST_REQUEST";
    public static final String GAME_PROVIDER_LIST_SNAPSHOT    = "GAME_PROVIDER_LIST_SNAPSHOT";
    public static final String EVENT_SIGNUP_REQUEST = "EVENT_SIGNUP_REQUEST";
    public static final String EVENT_SIGNUP_REMOVE_REQUEST = "EVENT_SIGNUP_REMOVE_REQUEST";
    public static final String EVENT_SIGNUP_STATUS_REQUEST = "EVENT_SIGNUP_STATUS_REQUEST";
    public static final String EVENT_SIGNUP_STATUS_SNAPSHOT = "EVENT_SIGNUP_STATUS_SNAPSHOT";

    public static final String HG_START = "HG_START";
    public static final String EVENT_RUNTIME_COMPLETE = "EVENT_RUNTIME_COMPLETE";
    public static final String EVENT_RUNTIME_STATE = "EVENT_RUNTIME_STATE";
    public static final String EVENT_RUNTIME_STOP = "EVENT_RUNTIME_STOP";
    public static final String GAME_SESSION_SNAPSHOT = "GAME_SESSION_SNAPSHOT";
    public static final String GAME_RESULT = "GAME_RESULT";

    // ===== Newsletters / mailbox =====
    public static final String NEWSLETTER_CREATE_REQUEST = "NEWSLETTER_CREATE_REQUEST";
    public static final String NEWSLETTER_LIST_REQUEST = "NEWSLETTER_LIST_REQUEST";
    public static final String NEWSLETTER_LIST_SNAPSHOT = "NEWSLETTER_LIST_SNAPSHOT";
    public static final String NEWSLETTER_READ_REQUEST = "NEWSLETTER_READ_REQUEST";
    public static final String NEWSLETTER_CONTENT = "NEWSLETTER_CONTENT";

    public static final String SPLEEF_START = "SPLEEF_START";
}
