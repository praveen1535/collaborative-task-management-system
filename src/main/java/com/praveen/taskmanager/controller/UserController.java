package com.praveen.taskmanager.controller;

import com.praveen.taskmanager.dto.Dtos.UserDto;
import com.praveen.taskmanager.repository.UserRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** Small utility endpoints: user list for pickers, and the health check. */
@RestController
public class UserController {

    private final UserRepository users;

    public UserController(UserRepository users) {
        this.users = users;
    }

    /** id + name + email + role only (never passwords). Used for assignee/member pickers. */
    @GetMapping("/api/users")
    public List<UserDto> users() {
        return users.findAll().stream().map(UserDto::from).toList();
    }

    @GetMapping("/api/health")
    public Map<String, String> health() {
        return Map.of("status", "UP", "app", "collaborative-task-management-system");
    }
}
