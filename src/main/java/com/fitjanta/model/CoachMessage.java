package com.fitjanta.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** One question to the meal coach and the answer it gave (kept so the chat shows history). */
@Entity
@Table(name = "coach_messages", indexes = @Index(name = "idx_coach_user", columnList = "user_id"))
public class CoachMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(length = 500)
    private String question;

    // The full reply as JSON (text, meal ideas, tips), so it can be shown again exactly
    @Lob
    @Column(columnDefinition = "TEXT")
    private String replyJson;

    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getQuestion() { return question; }
    public void setQuestion(String question) { this.question = question; }
    public String getReplyJson() { return replyJson; }
    public void setReplyJson(String replyJson) { this.replyJson = replyJson; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
