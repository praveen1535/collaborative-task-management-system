package com.praveen.taskmanager.service;

import com.praveen.taskmanager.dto.Dtos.*;
import com.praveen.taskmanager.model.Comment;
import com.praveen.taskmanager.model.Project;
import com.praveen.taskmanager.model.Task;
import com.praveen.taskmanager.model.TaskStatus;
import com.praveen.taskmanager.model.User;
import com.praveen.taskmanager.repository.CommentRepository;
import com.praveen.taskmanager.repository.TaskRepository;
import com.praveen.taskmanager.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class TaskService {

    private final TaskRepository tasks;
    private final CommentRepository comments;
    private final UserRepository users;
    private final ProjectService projectService;
    private final BroadcastService broadcast;

    public TaskService(TaskRepository tasks, CommentRepository comments, UserRepository users,
                       ProjectService projectService, BroadcastService broadcast) {
        this.tasks = tasks;
        this.comments = comments;
        this.users = users;
        this.projectService = projectService;
        this.broadcast = broadcast;
    }

    public List<TaskDto> listForProject(User user, Long projectId) {
        projectService.requireAccess(user, projectId);
        return tasks.findByProjectIdOrderByCreatedAtAsc(projectId).stream().map(TaskDto::from).toList();
    }

    @Transactional
    public TaskDto create(User user, Long projectId, TaskRequest request) {
        Project project = projectService.requireAccess(user, projectId);
        Task task = new Task(request.title().trim(), request.description(), request.priority(),
                project, findAssignee(request.assigneeId()), user);
        if (request.status() != null) task.setStatus(request.status());
        tasks.save(task);
        broadcast.taskEvent("TASK_CREATED", projectId, task.getId(),
                "Task '" + task.getTitle() + "' created", user.getName());
        return TaskDto.from(task);
    }

    @Transactional
    public TaskDto update(User user, Long taskId, TaskRequest request) {
        Task task = requireTaskWithAccess(user, taskId);
        task.setTitle(request.title().trim());
        task.setDescription(request.description());
        if (request.priority() != null) task.setPriority(request.priority());
        if (request.status() != null) task.setStatus(request.status());
        task.setAssignee(findAssignee(request.assigneeId()));
        tasks.save(task);
        broadcast.taskEvent("TASK_UPDATED", task.getProject().getId(), taskId,
                "Task '" + task.getTitle() + "' updated", user.getName());
        return TaskDto.from(task);
    }

    /** Any project member may move a task between TODO / IN_PROGRESS / DONE. */
    @Transactional
    public TaskDto updateStatus(User user, Long taskId, TaskStatus status) {
        if (status == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "status is required");
        }
        Task task = requireTaskWithAccess(user, taskId);
        task.setStatus(status);
        tasks.save(task);
        broadcast.taskEvent("TASK_STATUS_CHANGED", task.getProject().getId(), taskId,
                "Task '" + task.getTitle() + "' moved to " + status, user.getName());
        return TaskDto.from(task);
    }

    /** RBAC: only ADMIN may delete a task. */
    @Transactional
    public void delete(User user, Long taskId) {
        ProjectService.requireAdmin(user, "Only an ADMIN can delete tasks");
        Task task = requireTask(taskId);
        Long projectId = task.getProject().getId();
        String title = task.getTitle();
        comments.deleteByTaskId(taskId);
        tasks.delete(task);
        broadcast.taskEvent("TASK_DELETED", projectId, taskId,
                "Task '" + title + "' deleted", user.getName());
    }

    public List<CommentDto> listComments(User user, Long taskId) {
        requireTaskWithAccess(user, taskId);
        return comments.findByTaskIdOrderByCreatedAtAsc(taskId).stream().map(CommentDto::from).toList();
    }

    @Transactional
    public CommentDto addComment(User user, Long taskId, String text) {
        Task task = requireTaskWithAccess(user, taskId);
        Comment comment = comments.save(new Comment(text.trim(), task, user));
        broadcast.taskEvent("COMMENT_ADDED", task.getProject().getId(), taskId,
                user.getName() + " commented on '" + task.getTitle() + "'", user.getName());
        return CommentDto.from(comment);
    }

    // ---- helpers ----
    private Task requireTask(Long taskId) {
        return tasks.findById(taskId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Task not found"));
    }

    private Task requireTaskWithAccess(User user, Long taskId) {
        Task task = requireTask(taskId);
        projectService.requireAccess(user, task.getProject().getId());
        return task;
    }

    private User findAssignee(Long assigneeId) {
        if (assigneeId == null) return null;
        return users.findById(assigneeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Assignee not found"));
    }
}
