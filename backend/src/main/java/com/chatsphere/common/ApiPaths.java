package com.chatsphere.common;

/** Central REST/WS path constants shared by controllers and tests. */
public final class ApiPaths {

    public static final String BASE = "/api/v1";
    public static final String HEALTH = BASE + "/health";
    public static final String AUTH = BASE + "/auth";
    /** Unversioned alias required by the Phase 2 brief; both map to the same controllers. */
    public static final String AUTH_ALIAS = "/api/auth";
    public static final String USERS = BASE + "/users";
    public static final String USERS_ALIAS = "/api/users";
    public static final String CONVERSATIONS = BASE + "/conversations";
    /** Unversioned alias required by the Phase 3 brief; both map to the same controller. */
    public static final String CONVERSATIONS_ALIAS = "/api/conversations";
    public static final String MESSAGES = BASE + "/messages";
    public static final String ATTACHMENT = BASE + "/attachments";
    public static final String ATTACHMENT_ALIAS = "/api/attachments";
    public static final String REACTIONS = BASE + "/reactions";
    public static final String REACTIONS_ALIAS = "/api/reactions";
    public static final String REPLIES = BASE + "/replies";
    public static final String REPLIES_ALIAS = "/api/replies";
    public static final String WEBSOCKET = "/ws";

    private ApiPaths() {
    }
}
