package com.ticket.tracker.security;

/** The four built-in roles. Spring authorities are "ROLE_" + name. */
public final class RoleNames {
    public static final String ADMIN = "ADMIN";
    public static final String HR = "HR";
    public static final String AGENT = "AGENT";
    public static final String EMPLOYEE = "EMPLOYEE";

    private RoleNames() {
    }
}
