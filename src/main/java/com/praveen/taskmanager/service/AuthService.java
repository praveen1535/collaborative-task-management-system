package com.praveen.taskmanager.service;

import com.praveen.taskmanager.dto.Dtos.*;
import com.praveen.taskmanager.model.Role;
import com.praveen.taskmanager.model.User;
import com.praveen.taskmanager.repository.UserRepository;
import com.praveen.taskmanager.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public AuthResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (users.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email already registered");
        }
        // New sign-ups are MEMBERs. The seeded demo admin shows the ADMIN role.
        User user = users.save(new User(request.name().trim(), email,
                passwordEncoder.encode(request.password()), Role.MEMBER));
        return toAuthResponse(user);
    }

    public AuthResponse login(LoginRequest request) {
        User user = users.findByEmail(request.email().trim().toLowerCase())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
        return toAuthResponse(user);
    }

    /** The logged-in user, looked up by the email stored in the JWT. */
    public User currentUser(String email) {
        return users.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    private AuthResponse toAuthResponse(User user) {
        String token = jwtService.createToken(user.getEmail(), user.getRole().name());
        return new AuthResponse(token, UserDto.from(user));
    }
}
