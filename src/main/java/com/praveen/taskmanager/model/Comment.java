package com.praveen.taskmanager.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "comments")
public class Comment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 1000)
    private String text;

    @ManyToOne(fetch = FetchType.EAGER)
    private Task task;

    @ManyToOne(fetch = FetchType.EAGER)
    private User author;

    private LocalDateTime createdAt = LocalDateTime.now();

    public Comment() {
    }

    public Comment(String text, Task task, User author) {
        this.text = text;
        this.task = task;
        this.author = author;
    }

    public Long getId() { return id; }
    public String getText() { return text; }
    public Task getTask() { return task; }
    public User getAuthor() { return author; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
