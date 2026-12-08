package com.fitjanta.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** Membership of a crew. An athlete belongs to one crew at a time. */
@Entity
@Table(name = "crew_members",
        uniqueConstraints = @UniqueConstraint(columnNames = "user_id"),
        indexes = @Index(name = "idx_crew_members_crew", columnList = "crew_id"))
public class CrewMember {

    public static final String OWNER = "OWNER", MEMBER = "MEMBER";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "crew_id", nullable = false)
    private Long crewId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(length = 10)
    private String role;

    private LocalDateTime joinedAt;

    @PrePersist
    void onCreate() { if (joinedAt == null) joinedAt = LocalDateTime.now(); }

    public Long getId() { return id; }
    public Long getCrewId() { return crewId; }
    public void setCrewId(Long crewId) { this.crewId = crewId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getRole() { return role == null ? MEMBER : role; }
    public void setRole(String role) { this.role = role; }
    public boolean isOwner() { return OWNER.equals(getRole()); }
    public LocalDateTime getJoinedAt() { return joinedAt; }
}
