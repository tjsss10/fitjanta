package com.fitjanta.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** A post bookmarked by a user (private to that user). */
@Entity
@Table(name = "saved_posts",
        uniqueConstraints = @UniqueConstraint(columnNames = {"post_id", "user_id"}))
public class SavedPost {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long postId;
    private Long userId;
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }

    public Long getPostId() { return postId; }
    public void setPostId(Long postId) { this.postId = postId; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public LocalDateTime getCreatedAt() { return createdAt; }
}
