package com.libraryos.membership.repository;

import com.libraryos.membership.domain.Course;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CourseRepository extends JpaRepository<Course, UUID> {
    List<Course> findByDepartmentIdOrderByNameAsc(UUID departmentId);
}
