package com.ticket.tracker.dto;

import com.ticket.tracker.entity.User;

public record UserSummary(Long userId, String name) {

    public static UserSummary from(User u) {
        return u == null ? null : new UserSummary(u.getUserId(), u.getName());
    }
}
