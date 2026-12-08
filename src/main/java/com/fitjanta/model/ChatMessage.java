package com.fitjanta.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** One message in a room's chat. */
@Entity
@Table(name = "chat_messages", indexes = @Index(name = "idx_chat_room_id", columnList = "room_code, id"))
public class ChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "room_code", length = 12, nullable = false)
    private String roomCode;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(length = 1000)
    private String text;

    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getRoomCode() { return roomCode; }
    public void setRoomCode(String roomCode) { this.roomCode = roomCode; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getText() { return text; }
    public void setText(String text) { this.text = text; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
