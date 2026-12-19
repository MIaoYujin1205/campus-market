package com.campusmarket.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campusmarket.domain.CampusStatus;
import com.campusmarket.domain.Item;
import com.campusmarket.domain.ItemStatus;
import com.campusmarket.domain.Order;
import com.campusmarket.domain.OrderStatus;
import com.campusmarket.domain.PointsAccount;
import com.campusmarket.domain.PointsBucket;
import com.campusmarket.domain.PointsOwnerType;
import com.campusmarket.domain.PointsRequestStatus;
import com.campusmarket.domain.RechargeRequest;
import com.campusmarket.domain.Report;
import com.campusmarket.domain.ReportStatus;
import com.campusmarket.domain.Review;
import com.campusmarket.domain.User;
import com.campusmarket.domain.UserStatus;
import com.campusmarket.domain.WithdrawRequest;
import com.campusmarket.dto.AdminStatsDtos.AdminStatsView;
import com.campusmarket.dto.AdminStatsDtos.DailyStatView;
import com.campusmarket.mapper.ItemMapper;
import com.campusmarket.mapper.OrderMapper;
import com.campusmarket.mapper.PointsAccountMapper;
import com.campusmarket.mapper.RechargeRequestMapper;
import com.campusmarket.mapper.ReportMapper;
import com.campusmarket.mapper.ReviewMapper;
import com.campusmarket.mapper.UserMapper;
import com.campusmarket.mapper.WithdrawRequestMapper;

/**
 * 管理后台数据总览。直接按当前数据库统计，返回真实数量（演示环境的模拟数据）。
 * 统计只读，不缓存，方便管理员在处理举报/审核后立刻看到待办变化。
 */
@Service
public class AdminStatsService {

    private final UserMapper userMapper;
    private final ItemMapper itemMapper;
    private final OrderMapper orderMapper;
    private final PointsAccountMapper pointsAccountMapper;
    private final RechargeRequestMapper rechargeRequestMapper;
    private final WithdrawRequestMapper withdrawRequestMapper;
    private final ReportMapper reportMapper;
    private final ReviewMapper reviewMapper;

    public AdminStatsService(UserMapper userMapper, ItemMapper itemMapper, OrderMapper orderMapper,
                             PointsAccountMapper pointsAccountMapper, RechargeRequestMapper rechargeRequestMapper,
                             WithdrawRequestMapper withdrawRequestMapper, ReportMapper reportMapper,
                             ReviewMapper reviewMapper) {
        this.userMapper = userMapper;
        this.itemMapper = itemMapper;
        this.orderMapper = orderMapper;
        this.pointsAccountMapper = pointsAccountMapper;
        this.rechargeRequestMapper = rechargeRequestMapper;
        this.withdrawRequestMapper = withdrawRequestMapper;
        this.reportMapper = reportMapper;
        this.reviewMapper = reviewMapper;
    }

    public AdminStatsView overview() {
        LocalDate today = LocalDate.now();
        LocalDate firstDay = today.minusDays(6);
        LocalDateTime rangeStart = firstDay.atStartOfDay();
        LocalDateTime rangeEnd = today.plusDays(1).atStartOfDay();

        long userTotal = countUsers(null);
        long activeUsers = countUsers(UserStatus.ACTIVE);
        long bannedUsers = countUsers(UserStatus.BANNED);
        long verifiedUsers = count(userMapper.selectCount(Wrappers.<User>lambdaQuery()
                .eq(User::getCampusStatus, CampusStatus.VERIFIED)));
        long newUsers7d = count(userMapper.selectCount(Wrappers.<User>lambdaQuery()
                .ge(User::getCreatedAt, rangeStart)));

        long itemTotal = count(itemMapper.selectCount(null));
        long onSaleItems = countItems(ItemStatus.ON_SALE);
        long pendingItems = countItems(ItemStatus.PENDING);
        long soldItems = countItems(ItemStatus.SOLD);
        long newItems7d = count(itemMapper.selectCount(Wrappers.<Item>lambdaQuery()
                .ge(Item::getCreatedAt, rangeStart)));

        long orderTotal = count(orderMapper.selectCount(null));
        long completedOrders = countOrders(OrderStatus.COMPLETED);
        long refundingOrders = countOrders(OrderStatus.REFUNDING);
        long refundedOrders = countOrders(OrderStatus.REFUNDED);
        long cancelledOrders = countOrders(OrderStatus.CANCELLED);
        long completedOrderPoints = orderMapper.selectList(Wrappers.<Order>lambdaQuery()
                        .select(Order::getAmount)
                        .eq(Order::getStatus, OrderStatus.COMPLETED))
                .stream().mapToLong(order -> order.getAmount() == null ? 0L : order.getAmount()).sum();

        List<PointsAccount> accounts = pointsAccountMapper.selectList(null);
        long availablePoints = sumPoints(accounts, PointsOwnerType.USER, PointsBucket.AVAILABLE);
        long frozenPoints = sumPoints(accounts, PointsOwnerType.USER, PointsBucket.FROZEN);
        long escrowPoints = sumPoints(accounts, PointsOwnerType.PLATFORM, PointsBucket.ESCROW);

        long pendingRecharges = count(rechargeRequestMapper.selectCount(Wrappers.<RechargeRequest>lambdaQuery()
                .eq(RechargeRequest::getStatus, PointsRequestStatus.PENDING)));
        long pendingWithdrawals = count(withdrawRequestMapper.selectCount(Wrappers.<WithdrawRequest>lambdaQuery()
                .eq(WithdrawRequest::getStatus, PointsRequestStatus.PENDING)));
        long pendingReports = count(reportMapper.selectCount(Wrappers.<Report>lambdaQuery()
                .eq(Report::getStatus, ReportStatus.PENDING)));
        long reportTotal = count(reportMapper.selectCount(null));
        long reportUpheld = count(reportMapper.selectCount(Wrappers.<Report>lambdaQuery()
                .eq(Report::getStatus, ReportStatus.UPHELD)));

        List<Review> reviews = reviewMapper.selectList(null);
        long reviewCount = reviews.size();
        double averageRating = reviewCount == 0 ? 0.0
                : Math.round(reviews.stream().mapToInt(Review::getRating).average().orElse(0.0) * 100.0) / 100.0;

        List<User> recentUsers = userMapper.selectList(Wrappers.<User>lambdaQuery()
                .ge(User::getCreatedAt, rangeStart).lt(User::getCreatedAt, rangeEnd));
        List<Item> recentItems = itemMapper.selectList(Wrappers.<Item>lambdaQuery()
                .ge(Item::getCreatedAt, rangeStart).lt(Item::getCreatedAt, rangeEnd));
        List<Order> recentOrders = orderMapper.selectList(Wrappers.<Order>lambdaQuery()
                .ge(Order::getCreatedAt, rangeStart).lt(Order::getCreatedAt, rangeEnd));
        List<Order> recentCompleted = orderMapper.selectList(Wrappers.<Order>lambdaQuery()
                .ge(Order::getCompletedAt, rangeStart).lt(Order::getCompletedAt, rangeEnd));
        Map<LocalDate, Long> usersByDate = countByDate(recentUsers.stream().map(User::getCreatedAt).toList());
        Map<LocalDate, Long> itemsByDate = countByDate(recentItems.stream().map(Item::getCreatedAt).toList());
        Map<LocalDate, Long> ordersByDate = countByDate(recentOrders.stream().map(Order::getCreatedAt).toList());
        Map<LocalDate, Long> completedByDate = countByDate(recentCompleted.stream().map(Order::getCompletedAt).toList());
        List<DailyStatView> trend = firstDay.datesUntil(today.plusDays(1))
                .map(date -> new DailyStatView(date, usersByDate.getOrDefault(date, 0L),
                        itemsByDate.getOrDefault(date, 0L), ordersByDate.getOrDefault(date, 0L),
                        completedByDate.getOrDefault(date, 0L)))
                .toList();

        return new AdminStatsView(userTotal, activeUsers, bannedUsers, verifiedUsers, newUsers7d,
                itemTotal, onSaleItems, pendingItems, soldItems, newItems7d,
                orderTotal, completedOrders, refundingOrders, refundedOrders, cancelledOrders,
                completedOrderPoints, availablePoints, frozenPoints, escrowPoints,
                pendingRecharges, pendingWithdrawals, pendingReports, refundingOrders,
                reviewCount, averageRating, reportTotal, reportUpheld, trend);
    }

    private long countUsers(UserStatus status) {
        return count(status == null ? userMapper.selectCount(null)
                : userMapper.selectCount(Wrappers.<User>lambdaQuery().eq(User::getStatus, status)));
    }

    private long countItems(ItemStatus status) {
        return count(itemMapper.selectCount(Wrappers.<Item>lambdaQuery().eq(Item::getStatus, status)));
    }

    private long countOrders(OrderStatus status) {
        return count(orderMapper.selectCount(Wrappers.<Order>lambdaQuery().eq(Order::getStatus, status)));
    }

    private long sumPoints(List<PointsAccount> accounts, PointsOwnerType ownerType, PointsBucket bucket) {
        return accounts.stream()
                .filter(account -> account.getOwnerType() == ownerType && account.getBucket() == bucket)
                .mapToLong(account -> account.getBalance() == null ? 0L : account.getBalance())
                .sum();
    }

    private Map<LocalDate, Long> countByDate(List<LocalDateTime> timestamps) {
        return timestamps.stream()
                .filter(time -> time != null)
                .collect(Collectors.groupingBy(LocalDateTime::toLocalDate, Collectors.counting()));
    }

    private long count(Long value) {
        return value == null ? 0L : value;
    }
}
