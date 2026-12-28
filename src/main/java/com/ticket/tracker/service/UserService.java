package com.ticket.tracker.service;

import com.ticket.tracker.dto.CreateUserRequest;
import com.ticket.tracker.dto.UpdateUserRequest;
import com.ticket.tracker.dto.UserResponse;
import com.ticket.tracker.entity.Department;
import com.ticket.tracker.entity.Role;
import com.ticket.tracker.entity.User;
import com.ticket.tracker.exception.BadRequestException;
import com.ticket.tracker.exception.ConflictException;
import com.ticket.tracker.exception.ResourceNotFoundException;
import com.ticket.tracker.repository.DepartmentRepository;
import com.ticket.tracker.repository.RoleRepository;
import com.ticket.tracker.repository.UserRepository;
import com.ticket.tracker.security.CurrentUser;
import com.ticket.tracker.security.RoleNames;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final DepartmentRepository departmentRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository,
                       RoleRepository roleRepository,
                       DepartmentRepository departmentRepository,
                       PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.departmentRepository = departmentRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public UserResponse create(CreateUserRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("A user with this email already exists");
        }

        User user = new User();
        user.setName(request.name().trim());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(activeRole(request.roleId()));
        user.setDepartment(activeDepartment(request.departmentId()));
        user.setActive(true);

        return UserResponse.from(userRepository.save(user));
    }

    public UserResponse update(Long userId, UpdateUserRequest request) {
        User user = find(userId);
        boolean isSelf = CurrentUser.get().id().equals(userId);

        if (request.name() != null && !request.name().isBlank()) {
            user.setName(request.name().trim());
        }
        if (request.password() != null) {
            user.setPassword(passwordEncoder.encode(request.password()));
        }
        if (request.roleId() != null) {
            Role role = activeRole(request.roleId());
            if (isSelf && !role.getRoleId().equals(user.getRole().getRoleId())) {
                throw new BadRequestException("You cannot change your own role");
            }
            user.setRole(role);
        }
        if (request.departmentId() != null) {
            user.setDepartment(activeDepartment(request.departmentId()));
        }
        if (request.active() != null) {
            if (isSelf && !request.active()) {
                throw new BadRequestException("You cannot deactivate your own account");
            }
            user.setActive(request.active());
        }
        return UserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> list() {
        return userRepository.findAllByOrderByName().stream().map(UserResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse get(Long userId) {
        return UserResponse.from(find(userId));
    }

    /** Active agents, optionally limited to one department (used by HR when assigning a ticket). */
    @Transactional(readOnly = true)
    public List<UserResponse> agents(Long departmentId) {
        List<User> agents = departmentId == null
                ? userRepository.findByRoleRoleNameAndActiveTrue(RoleNames.AGENT)
                : userRepository.findByRoleRoleNameAndActiveTrueAndDepartmentDepartmentId(RoleNames.AGENT, departmentId);
        return agents.stream().map(UserResponse::from).toList();
    }

    private User find(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User " + userId + " not found"));
    }

    private Role activeRole(Long roleId) {
        return roleRepository.findById(roleId)
                .filter(Role::isActive)
                .orElseThrow(() -> new BadRequestException("Invalid or inactive role"));
    }

    private Department activeDepartment(Long departmentId) {
        return departmentRepository.findById(departmentId)
                .filter(Department::isActive)
                .orElseThrow(() -> new BadRequestException("Invalid or inactive department"));
    }
}
