package com.example.attendance.repository;

import com.example.attendance.entity.AttendanceRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface AttendanceRecordRepository extends JpaRepository<AttendanceRecord, Long> {

    boolean existsBySessionIdAndEnrollmentNoIgnoreCase(UUID sessionId, String enrollmentNo);

    @Query("""
        SELECT COUNT(ar) FROM AttendanceRecord ar
        JOIN AttendanceSession s ON ar.sessionId = s.sessionId
        WHERE (:sessionId IS NOT NULL AND ar.sessionId = :sessionId)
           OR (:sessionId IS NULL AND LOWER(s.subjectName) = LOWER(:subjectName) AND s.isActive = true)
    """)
    long countVerifiedAttendance(@Param("sessionId") UUID sessionId, @Param("subjectName") String subjectName);

    @Query("""
        SELECT ar.enrollmentNo AS enrollmentNo,
               st.name AS name,
               st.branch AS branch,
               st.collegeName AS collegeName,
               st.semester AS semester,
               st.photoUrl AS photoUrl,
               ar.markType AS markType,
               ar.scannedAt AS scannedAt,
               ar.isOutOfRange AS isOutOfRange
        FROM AttendanceRecord ar
        JOIN Student st ON LOWER(ar.enrollmentNo) = LOWER(st.enrollmentNo)
        WHERE ar.sessionId = :sessionId
        ORDER BY ar.scannedAt ASC
    """)
    List<SessionAttendanceRow> findDetailedListBySessionId(@Param("sessionId") UUID sessionId);

    interface SessionAttendanceRow {
        String getEnrollmentNo();
        String getName();
        String getBranch();
        String getCollegeName();
        String getSemester();
        String getPhotoUrl();
        AttendanceRecord.MarkType getMarkType();
        Instant getScannedAt();
        Boolean getIsOutOfRange();
    }
}