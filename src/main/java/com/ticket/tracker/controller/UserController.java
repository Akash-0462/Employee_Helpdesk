package com.ticket.tracker.controller;

import com.ticket.tracker.dto.CreateUserRequest;
import com.ticket.tracker.dto.UpdateUserRequest;
import com.ticket.tracker.dto.UserResponse;
import com.ticket.tracker.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.create(request));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<UserResponse> list() {
        return userService.list();
    }

    // HR picks an agent from this list when assigning a ticket.
    @GetMapping("/agents")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public List<UserResponse> agents(@RequestParam(required = false) Long departmentId) {
        return userService.agents(departmentId);
    }

    @GetMapping("/{userId}")
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse get(@PathVariable Long userId) {
        return userService.get(userId);
    }

    @PutMapping("/{userId}")
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse update(@PathVariable Long userId, @Valid @RequestBody UpdateUserRequest request) {
        return userService.update(userId, request);
    }
}
