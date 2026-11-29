package com.fitjanta.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "activities")
public class Activity {

    /** XP only counts for these. */
    public static final String VERIFIED = "VERIFIED";
    /** Logged by hand without proof: kept for calories, earns no XP. */
    public static final String UNVERIFIED = "UNVERIFIED";
    /** Removed after reports or failed checks: no XP. */
    public static final String REJECTED = "REJECTED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String type;
    private int duration;
    private double distance;
    private int calories;
    private String date;
    private Long userId;

    // ---- Proof (anti-cheat) ----
    private String status;          // VERIFIED / UNVERIFIED / REJECTED
    private String proof;           // GPS / PHOTO / NONE
    private Integer xp;             // XP this activity gives (0 unless verified)
    private String proofPhotoPath;  // /uploads/proofs/...
    @JsonIgnore
    private String photoHash;       // SHA-256, stops re-using the same photo
    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String routeJson;       // simplified GPS route [[lat,lng],...]
    private LocalDateTime startedAt;
    private LocalDateTime endedAt;
    private Double avgSpeedKmh;
    private Double maxSpeedKmh;
    private Integer reportCount;
    @Column(length = 300)
    private String verifyNote;

    public Activity() {
    }

    public Long getId() { return id; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public int getDuration() { return duration; }
    public void setDuration(int duration) { this.duration = duration; }

    public double getDistance() { return distance; }
    public void setDistance(double distance) { this.distance = distance; }

    public int getCalories() { return calories; }
    public void setCalories(int calories) { this.calories = calories; }

    public String getDate() { return date; }
    public void setDate(String date) { this.date = date; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getStatus() { return status == null ? UNVERIFIED : status; }
    public void setStatus(String status) { this.status = status; }

    public boolean isVerified() { return VERIFIED.equals(getStatus()); }

    /** Saved before proof existed (no status yet). */
    @JsonIgnore
    public boolean isLegacy() { return status == null; }

    public String getProof() { return proof == null ? "NONE" : proof; }
    public void setProof(String proof) { this.proof = proof; }

    public int getXp() { return xp == null ? 0 : xp; }
    public void setXp(Integer xp) { this.xp = xp; }

    public String getProofPhotoPath() { return proofPhotoPath; }
    public void setProofPhotoPath(String proofPhotoPath) { this.proofPhotoPath = proofPhotoPath; }

    public String getPhotoHash() { return photoHash; }
    public void setPhotoHash(String photoHash) { this.photoHash = photoHash; }

    public String getRouteJson() { return routeJson; }
    public void setRouteJson(String routeJson) { this.routeJson = routeJson; }

    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }

    public LocalDateTime getEndedAt() { return endedAt; }
    public void setEndedAt(LocalDateTime endedAt) { this.endedAt = endedAt; }

    public Double getAvgSpeedKmh() { return avgSpeedKmh; }
    public void setAvgSpeedKmh(Double avgSpeedKmh) { this.avgSpeedKmh = avgSpeedKmh; }

    public Double getMaxSpeedKmh() { return maxSpeedKmh; }
    public void setMaxSpeedKmh(Double maxSpeedKmh) { this.maxSpeedKmh = maxSpeedKmh; }

    public int getReportCount() { return reportCount == null ? 0 : reportCount; }
    public void setReportCount(Integer reportCount) { this.reportCount = reportCount; }

    public String getVerifyNote() { return verifyNote; }
    public void setVerifyNote(String verifyNote) { this.verifyNote = verifyNote; }
}
