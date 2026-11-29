package com.fitjanta.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** A member reporting a workout as fake. One report per member per workout. */
@Entity
@Table(name = "activity_reports",
        uniqueConstraints = @UniqueConstraint(columnNames = {"activity_id", "user_id"}))
public class ActivityReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long activityId;
    private Long userId;
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }

    public Long getActivityId() { return activityId; }
    public void setActivityId(Long activityId) { this.activityId = activityId; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public LocalDateTime getCreatedAt() { return createdAt; }
}
