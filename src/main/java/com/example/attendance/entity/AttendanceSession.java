package com.example.attendance.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "sessions")
public class AttendanceSession {
    @Id
    @Column(name = "session_id", nullable = false)
    private UUID sessionId;

    @Column(name = "teacher_id", nullable = false, length = 100)
    private String teacherId;

    @Column(name = "subject_name", nullable = false, length = 150)
    private String subjectName;

    @Column(nullable = false, length = 32)
    private String period;

    @Column(nullable = false, length = 32)
    private String semester;

    @Column(name = "room_name", nullable = false, length = 120)
    private String roomName;

    @Column(name = "target_lat")
    private Double targetLat;

    @Column(name = "target_lng")
    private Double targetLng;

    @Column(name = "allowed_radius_meters", nullable = false)
    private Float allowedRadiusMeters = 50.0f;

    @Column(name = "qr_secret_key", nullable = false)
    private String qrSecretKey;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public UUID getSessionId() { return sessionId; }
    public void setSessionId(UUID sessionId) { this.sessionId = sessionId; }
    public String getTeacherId() { return teacherId; }
    public void setTeacherId(String teacherId) { this.teacherId = teacherId; }
    public String getSubjectName() { return subjectName; }
    public void setSubjectName(String subjectName) { this.subjectName = subjectName; }
    public String getPeriod() { return period; }
    public void setPeriod(String period) { this.period = period; }
    public String getSemester() { return semester; }
    public void setSemester(String semester) { this.semester = semester; }
    public String getRoomName() { return roomName; }
    public void setRoomName(String roomName) { this.roomName = roomName; }
    public Double getTargetLat() { return targetLat; }
    public void setTargetLat(Double targetLat) { this.targetLat = targetLat; }
    public Double getTargetLng() { return targetLng; }
    public void setTargetLng(Double targetLng) { this.targetLng=targetLng; }
    public Float getAllowedRadiusMeters() { return allowedRadiusMeters; }
    public void setAllowedRadiusMeters(Float allowedRadiusMeters) { this.allowedRadiusMeters = allowedRadiusMeters; }
    public String getQrSecretKey() { return qrSecretKey; }
    public void setQrSecretKey(String qrSecretKey) { this.qrSecretKey = qrSecretKey; }
    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}