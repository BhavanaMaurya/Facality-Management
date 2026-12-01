package com.checkats.repository;

import com.checkats.entity.LeaveRequest;
import com.checkats.entity.enums.LeaveStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long>, JpaSpecificationExecutor<LeaveRequest> {

    @EntityGraph(attributePaths = {"user", "user.role", "user.department", "leaveType", "decidedBy"})
    Optional<LeaveRequest> findDetailedById(Long id);

    @Override
    @EntityGraph(attributePaths = {"user", "user.role", "user.department", "leaveType", "decidedBy"})
    Page<LeaveRequest> findAll(Specification<LeaveRequest> spec, Pageable pageable);

    boolean existsByLeaveTypeId(Long leaveTypeId);

    /** Pending or approved requests of the user that share at least one day with the range. */
    @Query("""
            select count(r) > 0 from LeaveRequest r
            where r.user.id = :userId and r.status in :statuses
              and r.fromDate <= :to and r.toDate >= :from""")
    boolean existsOverlapping(@Param("userId") Long userId, @Param("statuses") Collection<LeaveStatus> statuses,
                              @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** The user's requests of one type and status that start in [from, to). */
    @Query("""
            select r from LeaveRequest r
            where r.user.id = :userId and r.leaveType.id = :leaveTypeId and r.status in :statuses
              and r.fromDate >= :from and r.fromDate < :to
            order by r.fromDate""")
    List<LeaveRequest> findForLedger(@Param("userId") Long userId, @Param("leaveTypeId") Long leaveTypeId,
                                     @Param("statuses") Collection<LeaveStatus> statuses,
                                     @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** Days of the user's requests of one type and status that start in the given year. */
    @Query("""
            select coalesce(sum(r.days), 0) from LeaveRequest r
            where r.user.id = :userId and r.leaveType.id = :leaveTypeId and r.status = :status
              and r.fromDate >= :yearStart and r.fromDate < :nextYearStart""")
    BigDecimal sumDays(@Param("userId") Long userId, @Param("leaveTypeId") Long leaveTypeId,
                       @Param("status") LeaveStatus status,
                       @Param("yearStart") LocalDate yearStart, @Param("nextYearStart") LocalDate nextYearStart);
}
