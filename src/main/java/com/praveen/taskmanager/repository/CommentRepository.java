package com.praveen.taskmanager.repository;

import com.praveen.taskmanager.model.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CommentRepository extends JpaRepository<Comment, Long> {
    List<Comment> findByTaskIdOrderByCreatedAtAsc(Long taskId);
    void deleteByTaskId(Long taskId);
    void deleteByTaskProjectId(Long projectId);
}
