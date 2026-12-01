package com.checkats.service;

import com.checkats.dto.request.LeaveApplyRequest;
import com.checkats.dto.request.LeaveDecisionRequest;
import com.checkats.dto.response.LeaveBalanceResponse;
import com.checkats.dto.response.LeaveLedgerResponse;
import com.checkats.dto.response.LeaveRequestResponse;
import com.checkats.dto.response.PageResponse;
import com.checkats.entity.enums.LeaveStatus;
import com.checkats.security.AuthUser;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Leave requests follow the leave scope (SELF / DEPARTMENT / ALL). A request can be approved or rejected by anyone
 * whose role holds LEAVE_APPROVE, has a leave scope covering the applicant and outranks the applicant's role.
 */
public interface LeaveService {

    /** Requests inside the caller's leave scope; every filter is optional. */
    PageResponse<LeaveRequestResponse> list(AuthUser actor, LeaveStatus status, Long leaveTypeId, Long departmentId,
                                            Long userId, Integer year, String search, Pageable pageable);

    /** Pending requests the caller may decide now. */
    PageResponse<LeaveRequestResponse> pendingApprovals(AuthUser actor, Pageable pageable);

    LeaveRequestResponse get(AuthUser actor, Long id);

    /** Balances of the user (the caller when null) for the year (the current year when null). */
    List<LeaveBalanceResponse> balances(AuthUser actor, Long userId, Integer year);

    /** Month by month credits, leave taken and running balance of one leave type (the caller when userId is null). */
    LeaveLedgerResponse ledger(AuthUser actor, Long userId, Long leaveTypeId, Integer year);

    LeaveRequestResponse apply(AuthUser actor, LeaveApplyRequest request, MultipartFile attachment);

    /** The applicant withdraws their own request while it is pending. */
    LeaveRequestResponse cancel(AuthUser actor, Long id);

    LeaveRequestResponse approve(AuthUser actor, Long id, LeaveDecisionRequest request);

    LeaveRequestResponse reject(AuthUser actor, Long id, LeaveDecisionRequest request);

    Attachment attachment(AuthUser actor, Long id);

    record Attachment(Resource resource, String fileName, String contentType) {
    }
}
