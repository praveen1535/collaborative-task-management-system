package com.praveen.taskmanager.service;

import com.praveen.taskmanager.dto.Dtos.*;
import com.praveen.taskmanager.model.Project;
import com.praveen.taskmanager.model.Role;
import com.praveen.taskmanager.model.User;
import com.praveen.taskmanager.repository.CommentRepository;
import com.praveen.taskmanager.repository.ProjectRepository;
import com.praveen.taskmanager.repository.TaskRepository;
import com.praveen.taskmanager.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class ProjectService {

    private final ProjectRepository projects;
    private final TaskRepository tasks;
    private final CommentRepository comments;
    private final UserRepository users;
    private final BroadcastService broadcast;

    public ProjectService(ProjectRepository projects, TaskRepository tasks,
                          CommentRepository comments, UserRepository users,
                          BroadcastService broadcast) {
        this.projects = projects;
        this.tasks = tasks;
        this.comments = comments;
        this.users = users;
        this.broadcast = broadcast;
    }

    public List<ProjectDto> listFor(User user) {
        // Admins see everything; members see projects they belong to.
        List<Project> result = user.getRole() == Role.ADMIN
                ? projects.findAll()
                : projects.findByMembersId(user.getId());
        return result.stream().map(ProjectDto::from).toList();
    }

    @Transactional
    public ProjectDto create(User user, ProjectRequest request) {
        Project project = projects.save(new Project(request.name().trim(), request.description(), user));
        broadcast.projectEvent("PROJECT_CREATED", project.getId(),
                "Project '" + project.getName() + "' created", user.getName());
        return ProjectDto.from(project);
    }

    public ProjectDto get(User user, Long id) {
        return ProjectDto.from(requireAccess(user, id));
    }

    @Transactional
    public ProjectDto update(User user, Long id, ProjectRequest request) {
        Project project = requireAccess(user, id);
        project.setName(request.name().trim());
        project.setDescription(request.description());
        projects.save(project);
        broadcast.projectEvent("PROJECT_UPDATED", id,
                "Project '" + project.getName() + "' updated", user.getName());
        return ProjectDto.from(project);
    }

    /** RBAC: only ADMIN may delete a project. */
    @Transactional
    public void delete(User user, Long id) {
        requireAdmin(user, "Only an ADMIN can delete projects");
        Project project = requireProject(id);
        comments.deleteByTaskProjectId(id);
        tasks.deleteByProjectId(id);
        projects.delete(project);
        broadcast.projectEvent("PROJECT_DELETED", id,
                "Project '" + project.getName() + "' deleted", user.getName());
    }

    /** RBAC: only ADMIN may add members. */
    @Transactional
    public ProjectDto addMember(User user, Long id, String email) {
        requireAdmin(user, "Only an ADMIN can manage members");
        Project project = requireProject(id);
        User member = users.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "No registered user with email " + email));
        project.getMembers().add(member);
        projects.save(project);
        broadcast.projectEvent("MEMBER_ADDED", id,
                member.getName() + " added to '" + project.getName() + "'", user.getName());
        return ProjectDto.from(project);
    }

    /** RBAC: only ADMIN may remove members. The owner cannot be removed. */
    @Transactional
    public ProjectDto removeMember(User user, Long id, Long userId) {
        requireAdmin(user, "Only an ADMIN can manage members");
        Project project = requireProject(id);
        if (project.getOwner().getId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The project owner cannot be removed");
        }
        project.getMembers().removeIf(m -> m.getId().equals(userId));
        projects.save(project);
        broadcast.projectEvent("MEMBER_REMOVED", id,
                "A member was removed from '" + project.getName() + "'", user.getName());
        return ProjectDto.from(project);
    }

    // ---- helpers shared with TaskService ----
    public Project requireProject(Long id) {
        return projects.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found"));
    }

    public Project requireAccess(User user, Long id) {
        Project project = requireProject(id);
        boolean allowed = user.getRole() == Role.ADMIN
                || project.getMembers().stream().anyMatch(m -> m.getId().equals(user.getId()));
        if (!allowed) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not a member of this project");
        }
        return project;
    }

    public static void requireAdmin(User user, String message) {
        if (user.getRole() != Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, message);
        }
    }
}
