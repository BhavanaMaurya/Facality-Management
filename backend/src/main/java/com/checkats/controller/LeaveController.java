package com.checkats.controller;

import com.checkats.dto.request.LeaveApplyRequest;
import com.checkats.dto.request.LeaveDecisionRequest;
import com.checkats.dto.response.LeaveBalanceResponse;
import com.checkats.dto.response.LeaveLedgerResponse;
import com.checkats.dto.response.LeaveRequestResponse;
import com.checkats.dto.response.PageResponse;
import com.checkats.entity.enums.LeaveStatus;
import com.checkats.security.AuthUser;
import com.checkats.service.LeaveService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/leaves")
@RequiredArgsConstructor
public class LeaveController {

    private final LeaveService leaveService;

    @GetMapping
    public PageResponse<LeaveRequestResponse> list(@AuthenticationPrincipal AuthUser actor,
                                                   @RequestParam(required = false) LeaveStatus status,
                                                   @RequestParam(required = false) Long leaveTypeId,
                                                   @RequestParam(required = false) Long departmentId,
                                                   @RequestParam(required = false) Long userId,
                                                   @RequestParam(required = false) Integer year,
                                                   @RequestParam(required = false) String search,
                                                   @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC)
                                                   Pageable pageable) {
        return leaveService.list(actor, status, leaveTypeId, departmentId, userId, year, search, pageable);
    }

    @GetMapping("/pending-approvals")
    public PageResponse<LeaveRequestResponse> pendingApprovals(@AuthenticationPrincipal AuthUser actor,
                                                               @PageableDefault(size = 10, sort = "fromDate")
                                                               Pageable pageable) {
        return leaveService.pendingApprovals(actor, pageable);
    }

    @GetMapping("/balances")
    public List<LeaveBalanceResponse> balances(@AuthenticationPrincipal AuthUser actor,
                                               @RequestParam(required = false) Long userId,
                                               @RequestParam(required = false) Integer year) {
        return leaveService.balances(actor, userId, year);
    }

    @GetMapping("/ledger")
    public LeaveLedgerResponse ledger(@AuthenticationPrincipal AuthUser actor,
                                      @RequestParam(required = false) Long userId,
                                      @RequestParam Long leaveTypeId,
                                      @RequestParam(required = false) Integer year) {
        return leaveService.ledger(actor, userId, leaveTypeId, year);
    }

    @GetMapping("/{id}")
    public LeaveRequestResponse get(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id) {
        return leaveService.get(actor, id);
    }

    /** Multipart: a JSON part named {@code request} and an optional file part named {@code attachment}. */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public LeaveRequestResponse apply(@AuthenticationPrincipal AuthUser actor,
                                      @Valid @RequestPart("request") LeaveApplyRequest request,
                                      @RequestPart(value = "attachment", required = false) MultipartFile attachment) {
        return leaveService.apply(actor, request, attachment);
    }

    @PostMapping("/{id}/cancel")
    public LeaveRequestResponse cancel(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id) {
        return leaveService.cancel(actor, id);
    }

    @PostMapping("/{id}/approve")
    public LeaveRequestResponse approve(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id,
                                        @Valid @RequestBody LeaveDecisionRequest request) {
        return leaveService.approve(actor, id, request);
    }

    @PostMapping("/{id}/reject")
    public LeaveRequestResponse reject(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id,
                                       @Valid @RequestBody LeaveDecisionRequest request) {
        return leaveService.reject(actor, id, request);
    }

    @GetMapping("/{id}/attachment")
    public ResponseEntity<Resource> attachment(@AuthenticationPrincipal AuthUser actor, @PathVariable Long id) {
        LeaveService.Attachment attachment = leaveService.attachment(actor, id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(attachment.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
                        .filename(attachment.fileName(), StandardCharsets.UTF_8).build().toString())
                .body(attachment.resource());
    }
}
