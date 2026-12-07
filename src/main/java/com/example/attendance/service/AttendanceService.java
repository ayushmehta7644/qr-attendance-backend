package com.example.attendance.service;

import com.example.attendance.dto.AttendanceDtos.*;
import com.example.attendance.entity.AttendanceRecord;
import com.example.attendance.entity.AttendanceSession;
import com.example.attendance.entity.Student;
import com.example.attendance.entity.Teacher;
import com.example.attendance.repository.AttendanceRecordRepository;
import com.example.attendance.repository.SessionRepository;
import com.example.attendance.repository.StudentRepository;
import com.example.attendance.repository.TeacherRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;

@Service
public class AttendanceService {

    private static final long CLOCK_SKEW_BUFFER_SECONDS = 15L;

    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final SessionRepository sessionRepository;
    private final AttendanceRecordRepository recordRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${attendance.qr-slot-seconds:5}")
    private long qrSlotSeconds;

    @Value("${attendance.qr-grace-seconds:8}")
    private long qrGraceSeconds;

    @Value("${attendance.default-radius-meters:50.0}")
    private float defaultRadiusMeters;

    public AttendanceService(
        StudentRepository studentRepository,
        TeacherRepository teacherRepository,
        SessionRepository sessionRepository,
        AttendanceRecordRepository recordRepository,
        PasswordEncoder passwordEncoder
    ) {
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.sessionRepository = sessionRepository;
        this.recordRepository = recordRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public LoginResponse login(LoginRequest req) {
        String role = req.role().trim();
        String enrollment = req.enrollmentNo().trim();
        String rawPassword = req.password();

        if ("Student".equalsIgnoreCase(role)) {
            Student student = studentRepository.findByEnrollmentNoIgnoreCase(enrollment)
                .orElseThrow(() -> new IllegalArgumentException("Invalid enrollment number or password"));

            boolean passwordOk = passwordEncoder.matches(rawPassword, student.getPasswordHash())
                || rawPassword.equals(student.getPasswordHash());
            if (!passwordOk) {
                throw new IllegalArgumentException("Invalid enrollment number or password");
            }

            if (req.deviceId() != null && !req.deviceId().isBlank()) {
                String incomingDevice = req.deviceId().trim();
                if (student.getBoundDeviceId() == null || student.getBoundDeviceId().isBlank()) {
                    student.setBoundDeviceId(incomingDevice);
                    studentRepository.save(student);
                } else if (!student.getBoundDeviceId().equals(incomingDevice)) {
                    throw new SecurityException("Account is bound to another device");
                }
            }

            StudentProfileDto profile = new StudentProfileDto(
                student.getEnrollmentNo(),
                student.getName(),
                student.getBranch(),
                student.getSemester(),
                student.getCollegeName(),
                student.getPhotoUrl(),
                student.getBoundDeviceId()
            );
            return new LoginResponse("Student", null, null, null, profile);

        } else if ("Teacher".equalsIgnoreCase(role)) {
            Teacher teacher = teacherRepository.findByEnrollmentNoIgnoreCase(enrollment)
                .orElseThrow(() -> new IllegalArgumentException("Invalid teacher enrollment number or password"));

            boolean passwordOk = passwordEncoder.matches(rawPassword, teacher.getPasswordHash())
                || rawPassword.equals(teacher.getPasswordHash());
            if (!passwordOk) {
                throw new IllegalArgumentException("Invalid teacher enrollment number or password");
            }

            String room = Objects.toString(req.roomName(), "Room 101").trim();
            if (room.isEmpty()) {
                room = "Room 101";
            }

            AttendanceSession session = new AttendanceSession();
            session.setSessionId(UUID.randomUUID());
            session.setTeacherId(teacher.getEnrollmentNo());
            session.setSubjectName(Objects.toString(req.subjectName(), "General").trim());
            session.setPeriod(Objects.toString(req.period(), "I").trim());
            session.setSemester(Objects.toString(req.semester(), "1").trim());
            session.setRoomName(room);
            session.setTargetLat(req.targetLat());
            session.setTargetLng(req.targetLng());
            session.setAllowedRadiusMeters(defaultRadiusMeters);
            session.setQrSecretKey(UUID.randomUUID().toString().replace("-", ""));
            session.setIsActive(true);
            session.setCreatedAt(Instant.now());
            sessionRepository.save(session);

            return new LoginResponse(
                "Teacher",
                session.getSessionId(),
                session.getQrSecretKey(),
                session.getAllowedRadiusMeters(),
                null
            );
        }

        throw new IllegalArgumentException("Unsupported role: " + role);
    }

    @Transactional
    public AttendanceActionResponse markQrAttendance(MarkAttendanceRequest req) {
        Instant scannedAt = req.scannedAtEpochMillis() != null
            ? Instant.ofEpochMilli(req.scannedAtEpochMillis())
            : Instant.now();

        ParsedQr qr = parseAndValidateQr(req.qrPayload(), scannedAt);
        AttendanceSession session = sessionRepository.findById(qr.sessionId())
            .orElseThrow(() -> new IllegalArgumentException("Session not found"));

        if (!Boolean.TRUE.equals(session.getIsActive())) {
            throw new IllegalArgumentException("Session is closed");
        }

        if (!session.getSubjectName().equalsIgnoreCase(qr.subjectName())
            || !session.getPeriod().equalsIgnoreCase(qr.period())
            || !session.getSemester().equalsIgnoreCase(qr.semester())
            || !session.getRoomName().equalsIgnoreCase(qr.roomName())) {
            throw new IllegalArgumentException("QR payload fields do not match active session");
        }

        String expectedSig = signPayload(
            session.getQrSecretKey(),
            qr.sessionId(), qr.subjectName(), qr.period(), qr.semester(), qr.roomName(), qr.slotEpochSeconds()
        );
        if (!expectedSig.equalsIgnoreCase(qr.signature())) {
            throw new SecurityException("Invalid QR signature");
        }

        Student student = studentRepository.findByEnrollmentNoIgnoreCase(req.enrollmentNo().trim())
            .orElseThrow(() -> new IllegalArgumentException("Student not found: " + req.enrollmentNo()));

        String incomingDevice = req.deviceId() != null ? req.deviceId().trim() : "";
        if (student.getBoundDeviceId() != null && !student.getBoundDeviceId().isBlank()) {
            if (incomingDevice.isEmpty() || !student.getBoundDeviceId().equals(incomingDevice)) {
                throw new SecurityException("Device mismatch: proxy scan blocked");
            }
        } else if (!incomingDevice.isEmpty()) {
            student.setBoundDeviceId(incomingDevice);
            studentRepository.save(student);
        }

        if (recordRepository.existsBySessionIdAndEnrollmentNoIgnoreCase(session.getSessionId(), student.getEnrollmentNo())) {
            return new AttendanceActionResponse(true, "DUPLICATE", "Attendance already marked for this session", false);
        }

        boolean outOfRange = evaluateAuditoriumRange(session, req.studentLat(), req.studentLng());

        AttendanceRecord record = new AttendanceRecord();
        record.setSessionId(session.getSessionId());
        record.setEnrollmentNo(student.getEnrollmentNo());
        record.setMarkType(AttendanceRecord.MarkType.QR_SCAN);
        record.setScannedAt(scannedAt);
        record.setSyncedAt(Instant.now());
        record.setStudentLat(req.studentLat());
        record.setStudentLng(req.studentLng());
        record.setIsOutOfRange(outOfRange);

        try {
            recordRepository.save(record);
        } catch (DataIntegrityViolationException ex) {
            return new AttendanceActionResponse(true, "DUPLICATE", "Attendance already marked", outOfRange);
        }

        return new AttendanceActionResponse(true, "MARKED", "Attendance recorded", outOfRange);
    }

    @Transactional
    public SyncBatchResponse syncOfflineBatch(SyncBatchRequest batch) {
        int inserted = 0;
        int duplicates = 0;
        int rejected = 0;

        List<MarkAttendanceRequest> items = batch.records() != null ? batch.records() : List.of();
        for (MarkAttendanceRequest item : items) {
            try {
                AttendanceActionResponse res = markQrAttendance(item);
                if ("DUPLICATE".equals(res.status())) {
                    duplicates++;
                } else if (res.success()) {
                    inserted++;
                } else {
                    rejected++;
                }
            } catch (Exception ex) {
                rejected++;
            }
        }
        return new SyncBatchResponse(items.size(), inserted, duplicates, rejected);
    }

    @Transactional
    public AttendanceActionResponse markManualOverride(ManualAttendanceRequest req) {
        AttendanceSession session = sessionRepository.findById(req.sessionId())
            .orElseThrow(() -> new IllegalArgumentException("Session not found"));

        Student student = studentRepository.findByEnrollmentNoIgnoreCase(req.enrollmentNo().trim())
            .orElseThrow(() -> new IllegalArgumentException("Student not found: " + req.enrollmentNo()));

        if (recordRepository.existsBySessionIdAndEnrollmentNoIgnoreCase(session.getSessionId(), student.getEnrollmentNo())) {
            return new AttendanceActionResponse(true, "DUPLICATE", "Student already marked in this session", false);
        }

        boolean outOfRange = evaluateAuditoriumRange(session, req.studentLat(), req.studentLng());

        AttendanceRecord record = new AttendanceRecord();
        record.setSessionId(session.getSessionId());
        record.setEnrollmentNo(student.getEnrollmentNo());
        record.setMarkType(AttendanceRecord.MarkType.MANUAL_OVERRIDE);
        record.setScannedAt(Instant.now());
        record.setSyncedAt(Instant.now());
        record.setStudentLat(req.studentLat());
        record.setStudentLng(req.studentLng());
        record.setIsOutOfRange(outOfRange);

        try {
            recordRepository.save(record);
        } catch (DataIntegrityViolationException ex) {
            return new AttendanceActionResponse(true, "DUPLICATE", "Student already marked", outOfRange);
        }

        return new AttendanceActionResponse(true, "MANUAL_MARKED", "Manual attendance recorded", outOfRange);
    }

    private boolean evaluateAuditoriumRange(AttendanceSession session, Double lat, Double lng) {
        if (!"auditorium".equalsIgnoreCase(session.getRoomName())) {
            return false;
        }
        if (session.getTargetLat() == null || session.getTargetLng() == null || lat == null || lng == null) {
            return true;
        }
        double distanceMeters = haversineMeters(session.getTargetLat(), session.getTargetLng(), lat, lng);
        double allowed = session.getAllowedRadiusMeters() != null ? session.getAllowedRadiusMeters() : defaultRadiusMeters;
        return distanceMeters > allowed;
    }

    private double haversineMeters(double lat1, double lon1, double lat2, double lon2) {
        final double R = 6371000.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
            + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
            * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double clampedA = Math.min(1.0, Math.max(0.0, a));
        double c = 2 * Math.atan2(Math.sqrt(clampedA), Math.sqrt(1.0 - clampedA));
        return R * c;
    }

    private ParsedQr parseAndValidateQr(String payload, Instant scannedAt) {
        String[] parts = payload.trim().split("\\|");
        if (parts.length != 8 || !"ATTENDANCE".equals(parts[0])) {
            throw new IllegalArgumentException("Malformed QR payload");
        }
        UUID sessionId = UUID.fromString(parts[1].trim());
        String subject = parts[2].trim();
        String period = parts[3].trim();
        String semester = parts[4].trim();
        String room = parts[5].trim();
        long slotEpoch = Long.parseLong(parts[6].trim());
        String signature = parts[7].trim();

        long scannedEpochSec = scannedAt.getEpochSecond();
        long earliestValid = slotEpoch - CLOCK_SKEW_BUFFER_SECONDS;
        long latestValid = slotEpoch + Math.max(0L, qrSlotSeconds) + Math.max(0L, qrGraceSeconds) + CLOCK_SKEW_BUFFER_SECONDS;

        if (scannedEpochSec < earliestValid || scannedEpochSec > latestValid) {
            throw new IllegalArgumentException("QR code expired outside grace window");
        }
        return new ParsedQr(sessionId, subject, period, semester, room, slotEpoch, signature);
    }

    public static String signPayload(
        String secret, UUID sessionId, String subject, String period, String semester, String room, long slotEpoch
    ) {
        try {
            String data = sessionId + "|" + subject + "|" + period + "|" + semester + "|" + room + "|" + slotEpoch;
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] raw = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : raw) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to sign QR payload", e);
        }
    }

    private record ParsedQr(
        UUID sessionId, String subjectName, String period, String semester,
        String roomName, long slotEpochSeconds, String signature
    ) {}
}
