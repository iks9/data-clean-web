package com.dataclean.config;

public final class RequestUserContext {
    private static final ThreadLocal<String> CURRENT_USER = new ThreadLocal<String>();

    private RequestUserContext() {}

    public static void setUsername(String username) {
        if (username == null || username.trim().isEmpty()) {
            CURRENT_USER.remove();
            return;
        }
        CURRENT_USER.set(username.trim());
    }

    public static String getUsername() {
        String username = CURRENT_USER.get();
        return username == null || username.trim().isEmpty() ? "anonymous" : username;
    }

    public static void clear() {
        CURRENT_USER.remove();
    }
}
