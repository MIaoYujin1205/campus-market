package com.campusmarket.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.campusmarket.domain.PointsBucket;
import com.campusmarket.domain.PointsRequestStatus;
import com.campusmarket.domain.PointsTransactionType;
import com.campusmarket.domain.ReviewDecision;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 阶段三积分接口的入参与返回模型。金额单位为“模拟积分”，不是真实货币。
 */
public final class PointsDtos {

    private PointsDtos() {
    }

    public record AmountRequest(
            @NotNull(message = "积分数量不能为空")
            @Min(value = 1, message = "积分数量必须大于 0")
            @Max(value = 100000, message = "单次申请积分不能超过 100000")
            Long amount,
            @Size(max = 80, message = "客户端请求编号不能超过 80 个字符")
            String clientRequestId
    ) {
    }

    public record ReviewRequest(
            @NotNull(message = "审核决定不能为空")
            ReviewDecision decision,
            @Size(max = 300, message = "审核说明不能超过 300 字")
            String reason
    ) {
    }

    public record PointsSummaryView(
            long available,
            long frozen,
            long total,
            long withdrawable,
            long settledIncome,
            long pendingRecharge,
            long pendingWithdraw,
            boolean demoMode
    ) {
    }

    public record LedgerEntryView(
            PointsBucket bucket,
            long amount,
            long balanceAfter
    ) {
    }

    public record PointsTransactionView(
            Long id,
            String txnNo,
            PointsTransactionType type,
            long amount,
            String memo,
            String referenceType,
            Long referenceId,
            LocalDateTime createdAt,
            List<LedgerEntryView> entries
    ) {
    }

    public record PointsRequestView(
            Long id,
            Long userId,
            String userNickname,
            String userEmail,
            long amount,
            PointsRequestStatus status,
            String rejectReason,
            Long reviewedBy,
            LocalDateTime reviewedAt,
            LocalDateTime createdAt
    ) {
    }
}
