package com.ticket.tracker.security;

/** The logged-in user as seen by the rest of the app (set by JwtAuthFilter). */
public record AuthUser(Long id, String email, String role) {
}
