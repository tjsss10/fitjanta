package com.fitjanta.model;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** One day's prep check-in: weight, waist, how the athlete feels, an optional physique photo. */
@Entity
@Table(name = "prep_checkins",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "check_day"}),
        indexes = @Index(name = "idx_prep_checkins_user", columnList = "user_id"))
public class PrepCheckin {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "check_day", nullable = false)
    private LocalDate day;

    private Double weight;
    private Double waist;
    private Double sleepHours;
    private Integer hunger;   // 1 (none) .. 5 (starving)
    private Integer energy;   // 1 (flat) .. 5 (great)
    private Integer steps;

    @Column(length = 300)
    private String notes;

    @Column(length = 200)
    private String photoPath;

    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() { if (createdAt == null) createdAt = LocalDateTime.now(); }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public LocalDate getDay() { return day; }
    public void setDay(LocalDate day) { this.day = day; }
    public Double getWeight() { return weight; }
    public void setWeight(Double weight) { this.weight = weight; }
    public Double getWaist() { return waist; }
    public void setWaist(Double waist) { this.waist = waist; }
    public Double getSleepHours() { return sleepHours; }
    public void setSleepHours(Double sleepHours) { this.sleepHours = sleepHours; }
    public Integer getHunger() { return hunger; }
    public void setHunger(Integer hunger) { this.hunger = hunger; }
    public Integer getEnergy() { return energy; }
    public void setEnergy(Integer energy) { this.energy = energy; }
    public Integer getSteps() { return steps; }
    public void setSteps(Integer steps) { this.steps = steps; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public String getPhotoPath() { return photoPath; }
    public void setPhotoPath(String photoPath) { this.photoPath = photoPath; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
