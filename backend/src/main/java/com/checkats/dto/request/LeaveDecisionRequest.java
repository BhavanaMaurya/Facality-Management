package com.checkats.dto.request;

import jakarta.validation.constraints.Size;

/** @param remark optional when approving, required when rejecting */
public record LeaveDecisionRequest(@Size(max = 500) String remark) {
}
