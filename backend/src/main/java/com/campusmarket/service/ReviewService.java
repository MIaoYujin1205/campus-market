package com.campusmarket.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusmarket.common.BizException;
import com.campusmarket.domain.CreditReason;
import com.campusmarket.domain.NotificationType;
import com.campusmarket.domain.Order;
import com.campusmarket.domain.OrderStatus;
import com.campusmarket.domain.Review;
import com.campusmarket.domain.User;
import com.campusmarket.domain.UserStatus;
import com.campusmarket.dto.ReviewDtos.ReviewRequest;
import com.campusmarket.dto.ReviewDtos.ReviewView;
import com.campusmarket.dto.ReviewDtos.UserReviewPage;
import com.campusmarket.mapper.OrderMapper;
import com.campusmarket.mapper.ReviewMapper;
import com.campusmarket.mapper.UserMapper;

/**
 * 交易完成后的双向评价。
 *
 * 规则（演示用）：每个已完成订单的买卖双方各可评价对方一次，评分为 1–5 星。
 * 4–5 星给被评价人 +1 信用分，3 星不变，1–2 星 -2；信用分范围为 0–150。
 * 评价没有修改/删除入口，信用调整与评价写入处于同一事务，并以 REVIEW:<评价ID> 幂等。
 */
@Service
public class ReviewService {

    private static final int MAX_PAGE_SIZE = 100;

    private final ReviewMapper reviewMapper;
    private final OrderMapper orderMapper;
    private final UserMapper userMapper;
    private final CreditService creditService;
    private final NotificationService notificationService;

    public ReviewService(ReviewMapper reviewMapper, OrderMapper orderMapper, UserMapper userMapper,
                         CreditService creditService, NotificationService notificationService) {
        this.reviewMapper = reviewMapper;
        this.orderMapper = orderMapper;
        this.userMapper = userMapper;
        this.creditService = creditService;
        this.notificationService = notificationService;
    }

    @Transactional
    public ReviewView submit(Long reviewerId, Long orderId, ReviewRequest request) {
        Order order = orderId == null ? null : orderMapper.selectByIdForUpdate(orderId);
        if (order == null) {
            throw new BizException(HttpStatus.NOT_FOUND, "订单不存在");
        }
        boolean reviewerIsBuyer = order.getBuyerId().equals(reviewerId);
        boolean reviewerIsSeller = order.getSellerId().equals(reviewerId);
        if (!reviewerIsBuyer && !reviewerIsSeller) {
            throw new BizException(HttpStatus.FORBIDDEN, "只有订单交易双方可以评价");
        }
        if (order.getStatus() != OrderStatus.COMPLETED) {
            throw new BizException(HttpStatus.CONFLICT, "订单完成后才能评价");
        }
        if (request == null || request.rating() == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "请选择评分");
        }
        int rating = request.rating();
        if (rating < 1 || rating > 5) {
            throw new BizException(HttpStatus.BAD_REQUEST, "评分必须在 1 到 5 星之间");
        }
        String content = request.content() == null ? null : request.content().trim();
        if (content != null && content.isEmpty()) {
            content = null;
        }
        if (content != null && content.length() > 300) {
            throw new BizException(HttpStatus.BAD_REQUEST, "评价内容不能超过 300 个字符");
        }
        Long existing = reviewMapper.selectCount(Wrappers.<Review>lambdaQuery()
                .eq(Review::getOrderId, orderId)
                .eq(Review::getReviewerId, reviewerId));
        if (existing != null && existing > 0) {
            throw new BizException(HttpStatus.CONFLICT, "您已评价过该订单");
        }
        Long revieweeId = reviewerIsBuyer ? order.getSellerId() : order.getBuyerId();
        Review review = new Review();
        review.setOrderId(orderId);
        review.setReviewerId(reviewerId);
        review.setRevieweeId(revieweeId);
        review.setRating(rating);
        review.setContent(content);
        review.setCreatedAt(LocalDateTime.now());
        reviewMapper.insert(review);

        int delta = rating >= 4 ? 1 : (rating <= 2 ? -2 : 0);
        creditService.adjust(revieweeId, delta, CreditReason.REVIEW_RECEIVED,
                "REVIEW", review.getId(), "REVIEW:" + review.getId(),
                "订单评价：" + rating + " 星");
        notificationService.send(revieweeId, NotificationType.REVIEW_RECEIVED,
                "收到新的交易评价",
                (reviewerIsBuyer ? "买家" : "卖家") + "给你留下了 " + rating + " 星评价",
                "/users/" + revieweeId);
        return toView(review);
    }

    public UserReviewPage listForUser(Long userId, long page, long size) {
        User user = userId == null ? null : userMapper.selectById(userId);
        if (user == null || user.getStatus() != UserStatus.ACTIVE) {
            throw new BizException(HttpStatus.NOT_FOUND, "用户不存在");
        }
        long safePage = Math.max(1, page);
        long safeSize = Math.min(Math.max(1, size), MAX_PAGE_SIZE);
        LambdaQueryWrapper<Review> wrapper = Wrappers.<Review>lambdaQuery()
                .eq(Review::getRevieweeId, userId)
                .orderByDesc(Review::getCreatedAt)
                .orderByDesc(Review::getId);
        Page<Review> result = reviewMapper.selectPage(new Page<>(safePage, safeSize), wrapper);
        List<ReviewView> items = result.getRecords().stream().map(this::toView).toList();
        List<Review> ratings = reviewMapper.selectList(Wrappers.<Review>lambdaQuery()
                .select(Review::getRating)
                .eq(Review::getRevieweeId, userId));
        double average = ratings.isEmpty() ? 0.0
                : ratings.stream().mapToInt(Review::getRating).average().orElse(0.0);
        average = Math.round(average * 100.0) / 100.0;
        return new UserReviewPage(userId, result.getTotal(), average, items, safePage, safeSize, result.getTotal());
    }

    private ReviewView toView(Review review) {
        User reviewer = userMapper.selectById(review.getReviewerId());
        User reviewee = userMapper.selectById(review.getRevieweeId());
        return new ReviewView(review.getId(), review.getOrderId(), review.getReviewerId(),
                reviewer == null ? null : reviewer.getNickname(), review.getRevieweeId(),
                reviewee == null ? null : reviewee.getNickname(), review.getRating(),
                review.getContent(), review.getCreatedAt());
    }
}
