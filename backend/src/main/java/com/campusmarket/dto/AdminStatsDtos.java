package com.campusmarket.dto;

import java.time.LocalDate;
import java.util.List;

public final class AdminStatsDtos {

    private AdminStatsDtos() {
    }

    public record AdminStatsView(
            long userTotal,
            long activeUsers,
            long bannedUsers,
            long verifiedUsers,
            long newUsers7d,
            long itemTotal,
            long onSaleItems,
            long pendingItems,
            long soldItems,
            long newItems7d,
            long orderTotal,
            long completedOrders,
            long refundingOrders,
            long refundedOrders,
            long cancelledOrders,
            long completedOrderPoints,
            long availablePoints,
            long frozenPoints,
            long escrowPoints,
            long pendingRecharges,
            long pendingWithdrawals,
            long pendingReports,
            long pendingRefunds,
            long reviewCount,
            double averageRating,
            long reportTotal,
            long reportUpheld,
            List<DailyStatView> trend) {
    }

    public record DailyStatView(
            LocalDate date,
            long newUsers,
            long newItems,
            long newOrders,
            long completedOrders) {
    }
}
