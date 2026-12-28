package com.ticket.tracker.service;

import com.ticket.tracker.dto.LoginRequest;
import com.ticket.tracker.dto.LoginResponse;
import com.ticket.tracker.dto.UserResponse;
import com.ticket.tracker.entity.User;
import com.ticket.tracker.exception.UnauthorizedException;
import com.ticket.tracker.repository.UserRepository;
import com.ticket.tracker.security.CurrentUser;
import com.ticket.tracker.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public LoginResponse login(LoginRequest request) {
        // Same message for unknown email, wrong password and inactive user, so nothing is leaked.
        User user = userRepository.findByEmail(request.email().trim().toLowerCase())
                .filter(User::isActive)
                .filter(u -> passwordEncoder.matches(request.password(), u.getPassword()))
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));

        return new LoginResponse(jwtService.generateToken(user), "Bearer", UserResponse.from(user));
    }

    public UserResponse me() {
        User user = userRepository.findById(CurrentUser.get().id())
                .orElseThrow(() -> new UnauthorizedException("User no longer exists"));
        return UserResponse.from(user);
    }
}
