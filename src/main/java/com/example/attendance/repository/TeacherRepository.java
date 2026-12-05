package com.example.attendance.repository;

import com.example.attendance.entity.Teacher;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface TeacherRepository extends JpaRepository<Teacher, Long> {
    Optional<Teacher> findByEnrollmentNoIgnoreCase(String enrollmentNo);
}