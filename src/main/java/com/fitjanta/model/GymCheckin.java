package com.fitjanta.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** A verified gym visit. One per member per day. */
@Entity
@Table(name = "gym_checkins",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "check_day"}),
        indexes = @Index(name = "idx_gym_checkins_gym", columnList = "gym_id"))
public class GymCheckin {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "gym_id", nullable = false)
    private Long gymId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** yyyy-MM-dd, the same format activities use. */
    @Column(name = "check_day", length = 10, nullable = false)
    private String day;

    private int distanceM;
    private int accuracyM;
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() { if (createdAt == null) createdAt = LocalDateTime.now(); }

    public Long getId() { return id; }
    public Long getGymId() { return gymId; }
    public void setGymId(Long gymId) { this.gymId = gymId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getDay() { return day; }
    public void setDay(String day) { this.day = day; }
    public int getDistanceM() { return distanceM; }
    public void setDistanceM(int distanceM) { this.distanceM = distanceM; }
    public int getAccuracyM() { return accuracyM; }
    public void setAccuracyM(int accuracyM) { this.accuracyM = accuracyM; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
