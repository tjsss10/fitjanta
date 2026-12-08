package com.fitjanta.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * A member's place in a room. Joining needs permission:
 * PENDING (asked) -> APPROVED (can read and write) or REJECTED.
 * Moderators (role MOD) and FitJanta admins approve requests.
 */
@Entity
@Table(name = "room_members",
        uniqueConstraints = @UniqueConstraint(columnNames = {"room_code", "user_id"}),
        indexes = @Index(name = "idx_room_members_room", columnList = "room_code"))
public class RoomMember {

    public static final String PENDING = "PENDING", APPROVED = "APPROVED", REJECTED = "REJECTED";
    public static final String MEMBER = "MEMBER", MOD = "MOD";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "room_code", length = 12, nullable = false)
    private String roomCode;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(length = 10)
    private String status;

    @Column(length = 10)
    private String role;

    // The member's answer to the room's join question
    @Column(length = 300)
    private String note;

    private Long decidedBy;
    private LocalDateTime requestedAt;
    private LocalDateTime decidedAt;
    // Last message id the member has seen (for unread counts)
    private Long lastReadId;

    @PrePersist
    void onCreate() {
        if (requestedAt == null) requestedAt = LocalDateTime.now();
        if (role == null) role = MEMBER;
    }

    public Long getId() { return id; }
    public String getRoomCode() { return roomCode; }
    public void setRoomCode(String roomCode) { this.roomCode = roomCode; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRole() { return role == null ? MEMBER : role; }
    public void setRole(String role) { this.role = role; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public Long getDecidedBy() { return decidedBy; }
    public void setDecidedBy(Long decidedBy) { this.decidedBy = decidedBy; }
    public LocalDateTime getRequestedAt() { return requestedAt; }
    public void setRequestedAt(LocalDateTime requestedAt) { this.requestedAt = requestedAt; }
    public LocalDateTime getDecidedAt() { return decidedAt; }
    public void setDecidedAt(LocalDateTime decidedAt) { this.decidedAt = decidedAt; }
    public long getLastReadId() { return lastReadId == null ? 0 : lastReadId; }
    public void setLastReadId(Long lastReadId) { this.lastReadId = lastReadId; }

    public boolean isApproved() { return APPROVED.equals(status); }
    public boolean isMod() { return isApproved() && MOD.equals(getRole()); }
}
