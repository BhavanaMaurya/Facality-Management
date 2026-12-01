package com.checkats.controller;

import com.checkats.dto.request.LeaveTypeRequest;
import com.checkats.dto.request.UpdateStatusRequest;
import com.checkats.dto.response.LeaveTypeResponse;
import com.checkats.security.AuthUser;
import com.checkats.service.LeaveTypeService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/leave-types")
@RequiredArgsConstructor
public class LeaveTypeController {

    private final LeaveTypeService leaveTypeService;

    @GetMapping
    public List<LeaveTypeResponse> list(@AuthenticationPrincipal AuthUser actor, @RequestParam(required = false) Boolean active) {
        return leaveTypeService.list(actor, active);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LeaveTypeResponse create(@AuthenticationPrincipal AuthUser actor, @Valid @RequestBody LeaveTypeRequest request) {
        return leaveTypeService.create(actor, request);
    }

    @PutMapping("/{id}")
    public LeaveTypeResponse update(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id,
                                    @Valid @RequestBody LeaveTypeRequest request) {
        return leaveTypeService.update(actor, id, request);
    }

    @PatchMapping("/{id}/status")
    public LeaveTypeResponse setStatus(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id,
                                       @Valid @RequestBody UpdateStatusRequest request) {
        return leaveTypeService.setStatus(actor, id, request.active());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id) {
        leaveTypeService.delete(actor, id);
    }
}
