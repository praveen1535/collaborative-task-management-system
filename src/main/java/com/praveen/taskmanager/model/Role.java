package com.praveen.taskmanager.model;

public enum Role {
    ADMIN,   // can delete projects/tasks and manage project members
    MEMBER   // can create projects/tasks/comments and update task status
}
