package com.praveen.taskmanager.dto;

import com.praveen.taskmanager.model.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;

/**
 * All request/response shapes in one place, as simple Java records.
 * We return DTOs (never JPA entities) so passwords never leak and
 * there are no bidirectional JSON loops.
 */
public final class Dtos {
    private Dtos() {
    }

    // ---- Auth ----
    public record RegisterRequest(
            @NotBlank String name,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 6, message = "Password must be at least 6 characters") String password) {
    }

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {
    }

    public record AuthResponse(String token, UserDto user) {
    }

    public record UserDto(Long id, String name, String email, Role role) {
        public static UserDto from(User u) {
            return new UserDto(u.getId(), u.getName(), u.getEmail(), u.getRole());
        }
    }

    // ---- Projects ----
    public record ProjectRequest(@NotBlank String name, String description) {
    }

    public record ProjectDto(Long id, String name, String description,
                             UserDto owner, List<UserDto> members, LocalDateTime createdAt) {
        public static ProjectDto from(Project p) {
            return new ProjectDto(p.getId(), p.getName(), p.getDescription(),
                    UserDto.from(p.getOwner()),
                    p.getMembers().stream().map(UserDto::from).toList(),
                    p.getCreatedAt());
        }
    }

    public record MemberRequest(@NotBlank @Email String email) {
    }

    // ---- Tasks ----
    public record TaskRequest(@NotBlank String title, String description,
                              Priority priority, Long assigneeId, TaskStatus status) {
    }

    public record StatusRequest(TaskStatus status) {
    }

    public record TaskDto(Long id, String title, String description, TaskStatus status,
                          Priority priority, Long projectId, UserDto assignee,
                          UserDto createdBy, LocalDateTime createdAt) {
        public static TaskDto from(Task t) {
            return new TaskDto(t.getId(), t.getTitle(), t.getDescription(), t.getStatus(),
                    t.getPriority(), t.getProject().getId(),
                    t.getAssignee() == null ? null : UserDto.from(t.getAssignee()),
                    UserDto.from(t.getCreatedBy()), t.getCreatedAt());
        }
    }

    // ---- Comments ----
    public record CommentRequest(@NotBlank String text) {
    }

    public record CommentDto(Long id, String text, Long taskId, UserDto author, LocalDateTime createdAt) {
        public static CommentDto from(Comment c) {
            return new CommentDto(c.getId(), c.getText(), c.getTask().getId(),
                    UserDto.from(c.getAuthor()), c.getCreatedAt());
        }
    }

    // ---- WebSocket live event ----
    public record EventDto(String type, Long projectId, Long taskId, String message, String actor) {
    }
}
