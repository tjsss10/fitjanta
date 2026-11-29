package com.fitjanta.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** followerId follows followingId. */
@Entity
@Table(name = "follows",
        uniqueConstraints = @UniqueConstraint(columnNames = {"follower_id", "following_id"}),
        indexes = {@Index(name = "idx_follows_following", columnList = "following_id")})
public class Follow {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long followerId;
    private Long followingId;
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }

    public Long getFollowerId() { return followerId; }
    public void setFollowerId(Long followerId) { this.followerId = followerId; }

    public Long getFollowingId() { return followingId; }
    public void setFollowingId(Long followingId) { this.followingId = followingId; }

    public LocalDateTime getCreatedAt() { return createdAt; }
}
