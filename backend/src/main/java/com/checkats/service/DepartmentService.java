package com.checkats.service;

import com.checkats.dto.request.DepartmentRequest;
import com.checkats.dto.response.DepartmentResponse;
import com.checkats.security.AuthUser;

import java.util.List;

public interface DepartmentService {

    List<DepartmentResponse> list(AuthUser actor);

    DepartmentResponse get(AuthUser actor, Long id);

    DepartmentResponse create(AuthUser actor, DepartmentRequest request);

    DepartmentResponse update(AuthUser actor, Long id, DepartmentRequest request);

    DepartmentResponse setStatus(AuthUser actor, Long id, boolean active);

    void delete(AuthUser actor, Long id);
}
