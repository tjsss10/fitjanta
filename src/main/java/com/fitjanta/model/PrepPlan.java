package com.fitjanta.model;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** A competitor's contest prep: one active plan per athlete. */
@Entity
@Table(name = "prep_plans", uniqueConstraints = @UniqueConstraint(columnNames = "user_id"))
public class PrepPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(length = 120)
    private String showName;

    @Column(length = 60)
    private String division;

    private LocalDate showDate;
    private LocalDate startDate;
    private Double startWeight;
    private Double goalWeight;
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    void touch() { updatedAt = LocalDateTime.now(); }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getShowName() { return showName; }
    public void setShowName(String showName) { this.showName = showName; }
    public String getDivision() { return division; }
    public void setDivision(String division) { this.division = division; }
    public LocalDate getShowDate() { return showDate; }
    public void setShowDate(LocalDate showDate) { this.showDate = showDate; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public Double getStartWeight() { return startWeight; }
    public void setStartWeight(Double startWeight) { this.startWeight = startWeight; }
    public Double getGoalWeight() { return goalWeight; }
    public void setGoalWeight(Double goalWeight) { this.goalWeight = goalWeight; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
