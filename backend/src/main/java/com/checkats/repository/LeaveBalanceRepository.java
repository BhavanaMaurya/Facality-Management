package com.checkats.repository;

import com.checkats.entity.LeaveBalance;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;

public interface LeaveBalanceRepository extends JpaRepository<LeaveBalance, Long> {

    List<LeaveBalance> findByUserIdAndYear(Long userId, int year);

    /** Every year's balance of the user, for carry-forward. */
    List<LeaveBalance> findByUserId(Long userId);

    /** Locked so that two approvals for the same user and type cannot both spend the last days. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<LeaveBalance> findForUpdateByUserIdAndLeaveTypeIdAndYear(Long userId, Long leaveTypeId, int year);
}
