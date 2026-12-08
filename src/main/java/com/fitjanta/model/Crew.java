package com.fitjanta.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** A crew: a group of friends or gym mates who hold map zones together. Joined with an invite code. */
@Entity
@Table(name = "crews", uniqueConstraints = {
        @UniqueConstraint(columnNames = "name"),
        @UniqueConstraint(columnNames = "invite_code")})
public class Crew {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 40, nullable = false)
    private String name;

    @Column(length = 4, nullable = false)
    private String tag;

    @Column(length = 7)
    private String color;

    @Column(length = 60)
    private String city;

    private Long ownerId;

    @Column(name = "invite_code", length = 8, nullable = false)
    private String inviteCode;

    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() { if (createdAt == null) createdAt = LocalDateTime.now(); }

    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getTag() { return tag; }
    public void setTag(String tag) { this.tag = tag; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }
    public String getInviteCode() { return inviteCode; }
    public void setInviteCode(String inviteCode) { this.inviteCode = inviteCode; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
