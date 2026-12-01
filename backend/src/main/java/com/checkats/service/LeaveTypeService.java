package com.checkats.service;

import com.checkats.dto.request.LeaveTypeRequest;
import com.checkats.dto.response.LeaveTypeResponse;
import com.checkats.security.AuthUser;

import java.util.List;

public interface LeaveTypeService {

    /** Any leave scope can read the types; {@code active} null returns all. */
    List<LeaveTypeResponse> list(AuthUser actor, Boolean active);

    LeaveTypeResponse create(AuthUser actor, LeaveTypeRequest request);

    LeaveTypeResponse update(AuthUser actor, Long id, LeaveTypeRequest request);

    LeaveTypeResponse setStatus(AuthUser actor, Long id, boolean active);

    /** Only types never used by a request can be deleted; others are deactivated. */
    void delete(AuthUser actor, Long id);
}
