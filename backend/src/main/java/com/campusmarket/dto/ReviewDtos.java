package com.campusmarket.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.campusmarket.domain.CreditReason;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class ReviewDtos {

    private ReviewDtos() {
    }

    public record ReviewRequest(
            @NotNull(message = "请选择评分")
            @Min(value = 1, message = "评分必须在 1 到 5 星之间")
            @Max(value = 5, message = "评分必须在 1 到 5 星之间")
            Integer rating,
            @Size(max = 300, message = "评价内容不能超过 300 个字符")
            String content) {
    }

    public record ReviewView(
            Long id,
            Long orderId,
            Long reviewerId,
            String reviewerNickname,
            Long revieweeId,
            String revieweeNickname,
            Integer rating,
            String content,
            LocalDateTime createdAt) {
    }

    /**
     * 公开评价页：评价列表分页，同时返回该用户的累计评价数与平均分。
     */
    public record UserReviewPage(
            long userId,
            long reviewCount,
            double averageRating,
            List<ReviewView> items,
            long page,
            long size,
            long total) {
    }

    public record CreditLogView(
            Long id,
            int delta,
            int scoreBefore,
            int scoreAfter,
            CreditReason reason,
            String referenceType,
            Long referenceId,
            String note,
            LocalDateTime createdAt) {
    }

    public record CreditSummaryView(
            long userId,
            int creditScore,
            List<CreditLogView> items,
            long page,
            long size,
            long total) {
    }
}
