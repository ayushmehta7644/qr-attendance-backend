package com.example.attendance.repository;

import com.example.attendance.entity.AttendanceSession;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface SessionRepository extends JpaRepository<AttendanceSession, UUID> {
}