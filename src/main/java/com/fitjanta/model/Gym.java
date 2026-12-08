package com.fitjanta.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * A gym members can check in at. Each gym has a short code printed on its QR poster.
 * A check-in only counts when the phone's GPS is inside the gym's radius.
 * Gyms added by members wait for an admin before visits earn XP or appear on leaderboards.
 */
@Entity
@Table(name = "gyms", uniqueConstraints = @UniqueConstraint(columnNames = "code"))
public class Gym {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 8, nullable = false)
    private String code;

    @Column(length = 80, nullable = false)
    private String name;

    @Column(length = 80)
    private String area;

    @Column(length = 60)
    private String city;

    private double latitude;
    private double longitude;
    private int radiusM;
    private Long createdBy;
    private Boolean approved;
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() { if (createdAt == null) createdAt = LocalDateTime.now(); }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getArea() { return area; }
    public void setArea(String area) { this.area = area; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }
    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }
    public int getRadiusM() { return radiusM <= 0 ? 150 : radiusM; }
    public void setRadiusM(int radiusM) { this.radiusM = radiusM; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public boolean isApproved() { return approved != null && approved; }
    public void setApproved(boolean approved) { this.approved = approved; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
