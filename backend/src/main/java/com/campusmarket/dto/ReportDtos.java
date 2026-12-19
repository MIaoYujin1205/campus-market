package com.campusmarket.dto;

import java.time.LocalDateTime;

import com.campusmarket.domain.ReportDecision;
import com.campusmarket.domain.ReportReason;
import com.campusmarket.domain.ReportStatus;
import com.campusmarket.domain.ReportTargetType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class ReportDtos {

    private ReportDtos() {
    }

    public record CreateReportRequest(
            @NotNull(message = "请选择举报对象类型")
            ReportTargetType targetType,
            @NotNull(message = "请选择举报对象")
            Long targetId,
            @NotNull(message = "请选择举报原因")
            ReportReason reason,
            @NotBlank(message = "请填写举报说明")
            @Size(min = 5, max = 500, message = "举报说明需为 5 到 500 个字符")
            String description) {
    }

    public record ReportReviewRequest(
            @NotNull(message = "请选择处理结果")
            ReportDecision decision,
            @Size(max = 300, message = "处理说明不能超过 300 个字符")
            String note) {
    }

    public record ReportView(
            Long id,
            Long reporterId,
            String reporterNickname,
            ReportTargetType targetType,
            Long targetId,
            Long targetOwnerId,
            String targetOwnerNickname,
            String targetTitle,
            ReportReason reason,
            String description,
            ReportStatus status,
            String handlerNote,
            Long handledBy,
            String handledByNickname,
            LocalDateTime handledAt,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {
    }
}
