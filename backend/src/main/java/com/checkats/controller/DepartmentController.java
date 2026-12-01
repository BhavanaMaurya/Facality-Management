package com.checkats.controller;

import com.checkats.dto.request.DepartmentRequest;
import com.checkats.dto.request.UpdateStatusRequest;
import com.checkats.dto.response.DepartmentResponse;
import com.checkats.security.AuthUser;
import com.checkats.service.DepartmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/departments")
@RequiredArgsConstructor
public class DepartmentController {

    private final DepartmentService departmentService;

    @GetMapping
    public List<DepartmentResponse> list(@AuthenticationPrincipal AuthUser actor) {
        return departmentService.list(actor);
    }

    @GetMapping("/{id}")
    public DepartmentResponse get(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id) {
        return departmentService.get(actor, id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DepartmentResponse create(@AuthenticationPrincipal AuthUser actor, @Valid @RequestBody DepartmentRequest request) {
        return departmentService.create(actor, request);
    }

    @PutMapping("/{id}")
    public DepartmentResponse update(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id,
                                     @Valid @RequestBody DepartmentRequest request) {
        return departmentService.update(actor, id, request);
    }

    @PatchMapping("/{id}/status")
    public DepartmentResponse setStatus(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id,
                                        @Valid @RequestBody UpdateStatusRequest request) {
        return departmentService.setStatus(actor, id, request.active());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id) {
        departmentService.delete(actor, id);
    }
}
