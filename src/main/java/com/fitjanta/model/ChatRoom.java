package com.fitjanta.model;

import jakarta.persistence.*;

/** A goal-based group chat: BULK, CUT, LEAN or PREP. Seeded on start-up. */
@Entity
@Table(name = "chat_rooms")
public class ChatRoom {

    @Id
    @Column(length = 12)
    private String code;

    @Column(length = 40)
    private String name;

    @Column(length = 300)
    private String description;

    // What the join request should tell the moderators
    @Column(length = 200)
    private String joinQuestion;

    @Column(length = 40)
    private String icon;

    private int sortOrder;

    public ChatRoom() {
    }

    public ChatRoom(String code, String name, String description, String joinQuestion, String icon, int sortOrder) {
        this.code = code;
        this.name = name;
        this.description = description;
        this.joinQuestion = joinQuestion;
        this.icon = icon;
        this.sortOrder = sortOrder;
    }

    public String getCode() { return code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getJoinQuestion() { return joinQuestion; }
    public void setJoinQuestion(String joinQuestion) { this.joinQuestion = joinQuestion; }
    public String getIcon() { return icon; }
    public void setIcon(String icon) { this.icon = icon; }
    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }
}
