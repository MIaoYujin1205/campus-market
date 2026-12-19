package com.campusmarket.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.campusmarket.domain.OrderStatus;
import com.campusmarket.domain.ReviewDecision;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 阶段四订单接口的请求与响应。联系方式只在订单支付后向交易双方返回。
 */
public final class OrderDtos {

    private OrderDtos() {
    }

    public record CreateOrderRequest(
            @NotNull(message = "请选择要购买的商品") Long itemId) {
    }

    public record RefundRequest(
            @NotBlank(message = "请填写退款申请原因")
            @Size(max = 300, message = "退款申请原因不能超过 300 个字符")
            String reason) {
    }

    public record RefundReviewRequest(
            @NotNull(message = "请选择审核结果") ReviewDecision decision,
            @Size(max = 300, message = "审核说明不能超过 300 个字符") String reason) {
    }

    public record OrderLogView(
            Long id,
            OrderStatus fromStatus,
            OrderStatus toStatus,
            Long operatorId,
            String action,
            String note,
            LocalDateTime createdAt) {
    }

    public record ContactView(String wechat, String qq, String phone) {
    }

    public record OrderView(
            Long id,
            String orderNo,
            Long itemId,
            String itemTitle,
            String itemCoverUrl,
            Long buyerId,
            String buyerNickname,
            Long sellerId,
            String sellerNickname,
            long amount,
            OrderStatus status,
            String cancelReason,
            String refundReason,
            String refundReviewNote,
            ContactView buyerContact,
            ContactView sellerContact,
            LocalDateTime createdAt,
            LocalDateTime paidAt,
            LocalDateTime deliveredAt,
            LocalDateTime completedAt,
            LocalDateTime cancelledAt,
            LocalDateTime refundedAt,
            LocalDateTime updatedAt,
            List<OrderLogView> logs,
            boolean buyerReviewed,
            boolean sellerReviewed) {
    }
}
