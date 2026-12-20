package com.praveen.taskmanager.controller;

import com.praveen.taskmanager.dto.Dtos.*;
import com.praveen.taskmanager.model.User;
import com.praveen.taskmanager.service.AuthService;
import com.praveen.taskmanager.service.ProjectService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectService projectService;
    private final AuthService authService;

    public ProjectController(ProjectService projectService, AuthService authService) {
        this.projectService = projectService;
        this.authService = authService;
    }

    @GetMapping
    public List<ProjectDto> list(Authentication auth) {
        return projectService.listFor(current(auth));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectDto create(Authentication auth, @Valid @RequestBody ProjectRequest request) {
        return projectService.create(current(auth), request);
    }

    @GetMapping("/{id}")
    public ProjectDto get(Authentication auth, @PathVariable Long id) {
        return projectService.get(current(auth), id);
    }

    @PutMapping("/{id}")
    public ProjectDto update(Authentication auth, @PathVariable Long id,
                             @Valid @RequestBody ProjectRequest request) {
        return projectService.update(current(auth), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Authentication auth, @PathVariable Long id) {
        projectService.delete(current(auth), id);
    }

    @PostMapping("/{id}/members")
    public ProjectDto addMember(Authentication auth, @PathVariable Long id,
                                @Valid @RequestBody MemberRequest request) {
        return projectService.addMember(current(auth), id, request.email());
    }

    @DeleteMapping("/{id}/members/{userId}")
    public ProjectDto removeMember(Authentication auth, @PathVariable Long id, @PathVariable Long userId) {
        return projectService.removeMember(current(auth), id, userId);
    }

    private User current(Authentication auth) {
        return authService.currentUser(auth.getName());
    }
}
