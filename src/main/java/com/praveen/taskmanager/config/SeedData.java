package com.praveen.taskmanager.config;

import com.praveen.taskmanager.model.*;
import com.praveen.taskmanager.repository.CommentRepository;
import com.praveen.taskmanager.repository.ProjectRepository;
import com.praveen.taskmanager.repository.TaskRepository;
import com.praveen.taskmanager.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Demo data, created only when the database is empty.
 *   admin@demo.com  / Admin@123   (ADMIN)
 *   member@demo.com / Member@123  (MEMBER)
 */
@Component
public class SeedData implements CommandLineRunner {

    private final UserRepository users;
    private final ProjectRepository projects;
    private final TaskRepository tasks;
    private final CommentRepository comments;
    private final PasswordEncoder passwordEncoder;

    public SeedData(UserRepository users, ProjectRepository projects, TaskRepository tasks,
                    CommentRepository comments, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.projects = projects;
        this.tasks = tasks;
        this.comments = comments;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (users.count() > 0) return;

        User admin = users.save(new User("Demo Admin", "admin@demo.com",
                passwordEncoder.encode("Admin@123"), Role.ADMIN));
        User member = users.save(new User("Demo Member", "member@demo.com",
                passwordEncoder.encode("Member@123"), Role.MEMBER));

        Project project = new Project("Website Launch",
                "Plan and ship the new company website", admin);
        project.getMembers().add(member);
        projects.save(project);

        Task design = saveTask("Design homepage mockup", "Hero section, features and pricing blocks",
                Priority.HIGH, TaskStatus.DONE, project, member, admin);
        saveTask("Build REST API for tasks", "Spring Boot controllers, services and JPA repositories",
                Priority.HIGH, TaskStatus.IN_PROGRESS, project, admin, admin);
        saveTask("Add login page", "JWT login with role-based access (ADMIN / MEMBER)",
                Priority.MEDIUM, TaskStatus.IN_PROGRESS, project, member, admin);
        saveTask("Write README and deploy", "Document setup and deploy the single jar to Render",
                Priority.MEDIUM, TaskStatus.TODO, project, admin, member);
        saveTask("Collect user feedback", "Share the demo link and note improvement ideas",
                Priority.LOW, TaskStatus.TODO, project, null, member);

        comments.save(new Comment("Mockup approved by the team, moving to development.", design, admin));
    }

    private Task saveTask(String title, String description, Priority priority, TaskStatus status,
                          Project project, User assignee, User createdBy) {
        Task task = new Task(title, description, priority, project, assignee, createdBy);
        task.setStatus(status);
        return tasks.save(task);
    }
}
