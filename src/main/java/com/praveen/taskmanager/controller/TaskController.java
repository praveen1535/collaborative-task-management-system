package com.praveen.taskmanager.controller;

import com.praveen.taskmanager.dto.Dtos.*;
import com.praveen.taskmanager.model.User;
import com.praveen.taskmanager.service.AuthService;
import com.praveen.taskmanager.service.TaskService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class TaskController {

    private final TaskService taskService;
    private final AuthService authService;

    public TaskController(TaskService taskService, AuthService authService) {
        this.taskService = taskService;
        this.authService = authService;
    }

    @GetMapping("/api/projects/{projectId}/tasks")
    public List<TaskDto> list(Authentication auth, @PathVariable Long projectId) {
        return taskService.listForProject(current(auth), projectId);
    }

    @PostMapping("/api/projects/{projectId}/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    public TaskDto create(Authentication auth, @PathVariable Long projectId,
                          @Valid @RequestBody TaskRequest request) {
        return taskService.create(current(auth), projectId, request);
    }

    @PutMapping("/api/tasks/{id}")
    public TaskDto update(Authentication auth, @PathVariable Long id,
                          @Valid @RequestBody TaskRequest request) {
        return taskService.update(current(auth), id, request);
    }

    @PatchMapping("/api/tasks/{id}/status")
    public TaskDto updateStatus(Authentication auth, @PathVariable Long id,
                                @RequestBody StatusRequest request) {
        return taskService.updateStatus(current(auth), id, request.status());
    }

    @DeleteMapping("/api/tasks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Authentication auth, @PathVariable Long id) {
        taskService.delete(current(auth), id);
    }

    @GetMapping("/api/tasks/{id}/comments")
    public List<CommentDto> comments(Authentication auth, @PathVariable Long id) {
        return taskService.listComments(current(auth), id);
    }

    @PostMapping("/api/tasks/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentDto addComment(Authentication auth, @PathVariable Long id,
                                 @Valid @RequestBody CommentRequest request) {
        return taskService.addComment(current(auth), id, request.text());
    }

    private User current(Authentication auth) {
        return authService.currentUser(auth.getName());
    }
}
