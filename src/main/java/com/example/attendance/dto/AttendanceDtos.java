package com.example.attendance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

public class AttendanceDtos {

    public record LoginRequest(
        @NotBlank String role,
        @NotBlank String enrollmentNo,
        @NotBlank String password,
        String deviceId,
        String subjectName,
        String period,
        String semester,
        String roomName,
        Double targetLat,
        Double targetLng
    ) {}

    public record StudentProfileDto(
        String enrollmentNo,
        String name,
        String branch,
        String semester,
        String collegeName,
        String photoUrl,
        String boundDeviceId
    ) {}

    public record LoginResponse(
        String role,
        UUID sessionId,
        String qrSecretKey,
        Float allowedRadiusMeters,
        StudentProfileDto student
    ) {}

    public record MarkAttendanceRequest(
        @NotBlank String enrollmentNo,
        @NotBlank String deviceId,
        @NotBlank String qrPayload,
        Long scannedAtEpochMillis,
        Double studentLat,
        Double studentLng
    ) {}

    public record OfflineAttendanceItem(
        @NotBlank String studentEnrollment,
        @NotBlank String sessionId,
        String subjectName,
        String period,
        String roomName,
        String branch,
        long markedAtEpochMillis
    ) {}

    public record SyncBatchRequest(
        @NotNull List<MarkAttendanceRequest> records
    ) {}

    public record ManualAttendanceRequest(
        @NotNull UUID sessionId,
        @NotBlank String enrollmentNo,
        Double studentLat,
        Double studentLng
    ) {}

    public record AttendanceActionResponse(
        boolean success,
        String status,
        String message,
        boolean outOfRange
    ) {}

    public record SyncBatchResponse(
        int totalReceived,
        int inserted,
        int skippedDuplicates,
        int rejected
    ) {}
}