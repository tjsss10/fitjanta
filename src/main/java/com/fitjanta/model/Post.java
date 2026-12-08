package com.fitjanta.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * A post in the feed. Three kinds:
 *   PHOTO: a photo with a caption
 *   VIDEO: a short video clip (imagePath holds its cover frame)
 *   TEXT:  a written post, like a tweet, shown on a coloured card
 * Media files are stored in MySQL (see ImageStorageService / VideoStorageService).
 */
@Entity
@Table(name = "posts")
public class Post {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;

    @Column(length = 2200)
    private String caption;

    private String imagePath;

    // PHOTO / VIDEO / TEXT (null on posts made before videos and text posts existed = PHOTO)
    @Column(length = 10)
    private String type;

    // /uploads/videos/<uuid>.mp4 for video posts
    private String videoPath;

    // Background style (0-5) of a text post card
    private Integer textStyle;

    // When the caption was last edited
    private LocalDateTime editedAt;

    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public Long getId() { return id; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getCaption() { return caption; }
    public void setCaption(String caption) { this.caption = caption; }

    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }

    public LocalDateTime getCreatedAt() { return createdAt; }

    public String getType() { return type == null ? "PHOTO" : type; }
    public void setType(String type) { this.type = type; }

    public String getVideoPath() { return videoPath; }
    public void setVideoPath(String videoPath) { this.videoPath = videoPath; }

    public int getTextStyle() { return textStyle == null ? 0 : textStyle; }
    public void setTextStyle(Integer textStyle) { this.textStyle = textStyle; }

    public LocalDateTime getEditedAt() { return editedAt; }
    public void setEditedAt(LocalDateTime editedAt) { this.editedAt = editedAt; }
}
