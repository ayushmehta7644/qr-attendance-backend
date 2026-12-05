package com.example.attendance.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "attendance_records",
    uniqueConstraints = @UniqueConstraint(
        name = "uq_attendance_session_enrollment",
        columnNames = {"session_id", "enrollment_no"}
    )
)
public class AttendanceRecord {

    public enum MarkType {
        QR_SCAN, MANUAL_OVERRIDE
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false)
    private UUID sessionId;

    @Column(name = "enrollment_no", nullable = false, length = 64)
    private String enrollmentNo;

    @Enumerated(EnumType.STRING)
    @Column(name = "mark_type", nullable = false, length = 24)
    private MarkType markType;

    @Column(name = "scanned_at", nullable = false)
    private Instant scannedAt;

    @Column(name = "synced_at", nullable = false)
    private Instant syncedAt;

    @Column(name = "student_lat")
    private Double studentLat;

    @Column(name = "student_lng")
    private Double studentLng;

    @Column(name = "is_out_of_range", nullable = false)
    private Boolean isOutOfRange = false;

    public Long getId() { return id; }
    public UUID getSessionId() { return sessionId; }
    public void setSessionId(UUID sessionId) { this.sessionId = sessionId; }
    public String getEnrollmentNo() { return enrollmentNo; }
    public void setEnrollmentNo(String enrollmentNo) { this.enrollmentNo = enrollmentNo; }
    public MarkType getMarkType() { return markType; }
    public void setMarkType(MarkType markType) { this.markType = markType; }
    public Instant getScannedAt() { return scannedAt; }
    public void setScannedAt(Instant scannedAt) { this.scannedAt = scannedAt; }
    public Instant getSyncedAt() { return syncedAt; }
    public void setSyncedAt(Instant syncedAt) { this.syncedAt = syncedAt; }
    public Double getStudentLat() { return studentLat; }
    public void setStudentLat(Double studentLat) { this.studentLat = studentLat; }
    public Double getStudentLng() { return studentLng; }
    public void setStudentLng(Double studentLng) { this.studentLng=studentLng; }
    public Boolean getIsOutOfRange() { return isOutOfRange; }
    public void setIsOutOfRange(Boolean isOutOfRange) { this.isOutOfRange = isOutOfRange; }
}