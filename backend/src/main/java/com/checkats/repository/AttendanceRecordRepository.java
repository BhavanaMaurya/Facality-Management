package com.checkats.repository;

import com.checkats.entity.AttendanceRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AttendanceRecordRepository extends JpaRepository<AttendanceRecord, Long>,
        JpaSpecificationExecutor<AttendanceRecord> {

    @EntityGraph(attributePaths = {"markedBy", "leaveRequest", "leaveRequest.leaveType"})
    Optional<AttendanceRecord> findByUserIdAndDate(Long userId, LocalDate date);

    @EntityGraph(attributePaths = {"markedBy", "leaveRequest", "leaveRequest.leaveType"})
    List<AttendanceRecord> findByUserIdInAndDate(Collection<Long> userIds, LocalDate date);

    @EntityGraph(attributePaths = {"markedBy", "leaveRequest", "leaveRequest.leaveType"})
    List<AttendanceRecord> findByUserIdInAndDateBetween(Collection<Long> userIds, LocalDate from, LocalDate to);

    @EntityGraph(attributePaths = {"markedBy", "leaveRequest", "leaveRequest.leaveType"})
    List<AttendanceRecord> findByUserIdAndDateBetweenOrderByDate(Long userId, LocalDate from, LocalDate to);

    @Override
    @EntityGraph(attributePaths = {"user", "user.role", "user.department", "markedBy", "leaveRequest", "leaveRequest.leaveType"})
    Page<AttendanceRecord> findAll(Specification<AttendanceRecord> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"user", "user.role", "user.department", "markedBy", "leaveRequest", "leaveRequest.leaveType"})
    List<AttendanceRecord> findAll(Specification<AttendanceRecord> spec, Sort sort);
}
