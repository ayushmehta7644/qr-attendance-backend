package com.example.attendance.controller;

import com.example.attendance.dto.AttendanceDtos.*;
import com.example.attendance.repository.AttendanceRecordRepository;
import com.example.attendance.service.AttendanceService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class AttendanceController {

    private final AttendanceService attendanceService;
    private final AttendanceRecordRepository recordRepository;

    public AttendanceController(
        AttendanceService attendanceService,
        AttendanceRecordRepository recordRepository
    ) {
        this.attendanceService = attendanceService;
        this.recordRepository = recordRepository;
    }

    @PostMapping("/auth/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(attendanceService.login(request));
    }

    @PostMapping("/attendance/mark")
    public ResponseEntity<AttendanceActionResponse> mark(@Valid @RequestBody MarkAttendanceRequest request) {
        return ResponseEntity.ok(attendanceService.markQrAttendance(request));
    }

    @PostMapping("/attendance/sync")
    public ResponseEntity<SyncBatchResponse> sync(@Valid @RequestBody SyncBatchRequest request) {
        return ResponseEntity.ok(attendanceService.syncOfflineBatch(request));
    }

    @PostMapping("/attendance/manual")
    public ResponseEntity<AttendanceActionResponse> manual(@Valid @RequestBody ManualAttendanceRequest request) {
        return ResponseEntity.ok(attendanceService.markManualOverride(request));
    }

    @GetMapping("/attendance/count")
    public ResponseEntity<Map<String, Long>> count(
        @RequestParam(required = false) UUID sessionId,
        @RequestParam(required = false) String subjectName
    ) {
        long count = recordRepository.countVerifiedAttendance(sessionId, subjectName);
        return ResponseEntity.ok(Map.of("count", count));
    }

    @GetMapping("/attendance/session/{session_id}/list")
    public ResponseEntity<List<AttendanceRecordRepository.SessionAttendanceRow>> sessionList(
        @PathVariable("session_id") UUID sessionId
    ) {
        return ResponseEntity.ok(recordRepository.findDetailedListBySessionId(sessionId));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex) {
        String msg = ex.getBindingResult().getFieldErrors().stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .findFirst()
                .orElse("Invalid request fields");
        return ResponseEntity.badRequest().body(Map.of("success", false, "message", msg));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleUnreadable(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "Malformed JSON / field type mismatch"
        ));
    }

    @ExceptionHandler({IllegalArgumentException.class, SecurityException.class})
    public ResponseEntity<Map<String, Object>> handleBadRequest(RuntimeException ex) {
        HttpStatus status = ex instanceof SecurityException ? HttpStatus.FORBIDDEN : HttpStatus.BAD_REQUEST;
        return ResponseEntity.status(status).body(Map.of("success", false, "message", ex.getMessage()));
    }
}
