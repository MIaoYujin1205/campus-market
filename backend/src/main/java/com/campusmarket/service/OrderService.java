package com.campusmarket.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusmarket.common.BizException;
import com.campusmarket.common.PageResult;
import com.campusmarket.domain.AdminAuditLog;
import com.campusmarket.domain.FileAsset;
import com.campusmarket.domain.Item;
import com.campusmarket.domain.ItemImage;
import com.campusmarket.domain.ItemStatus;
import com.campusmarket.domain.NotificationType;
import com.campusmarket.domain.Order;
import com.campusmarket.domain.OrderStatus;
import com.campusmarket.domain.OrderStatusLog;
import com.campusmarket.domain.PointsBucket;
import com.campusmarket.domain.PointsOwnerType;
import com.campusmarket.domain.PointsTransactionType;
import com.campusmarket.domain.ReviewDecision;
import com.campusmarket.domain.Review;
import com.campusmarket.domain.User;
import com.campusmarket.domain.UserStatus;
import com.campusmarket.dto.OrderDtos.ContactView;
import com.campusmarket.dto.OrderDtos.CreateOrderRequest;
import com.campusmarket.dto.OrderDtos.OrderLogView;
import com.campusmarket.dto.OrderDtos.OrderView;
import com.campusmarket.dto.OrderDtos.RefundRequest;
import com.campusmarket.dto.OrderDtos.RefundReviewRequest;
import com.campusmarket.mapper.AdminAuditLogMapper;
import com.campusmarket.mapper.FileAssetMapper;
import com.campusmarket.mapper.ItemImageMapper;
import com.campusmarket.mapper.ItemMapper;
import com.campusmarket.mapper.OrderMapper;
import com.campusmarket.mapper.OrderStatusLogMapper;
import com.campusmarket.mapper.ReviewMapper;
import com.campusmarket.mapper.UserMapper;
import com.campusmarket.service.PointsLedgerService.Posting;

/**
 * 订单与积分托管的状态机。
 *
 * 积分路径：买家可用 → 支付进入平台托管 → 确认收货结算给卖家。
 * 退款路径：买家申请 → 卖家或管理员审核 → 托管退回买家可用。
 * 所有资金相关状态变化都必须经过 PointsLedgerService，不能直接修改积分余额。
 */
@Service
public class OrderService {

    private static final int UNPAID_TIMEOUT_MINUTES = 15;
    private static final int AUTO_CONFIRM_DAYS = 7;
    private static final int MAX_PAGE_SIZE = 100;
    private static final String ORDER_NOT_FOUND = "订单不存在";

    private final OrderMapper orderMapper;
    private final OrderStatusLogMapper orderStatusLogMapper;
    private final ItemMapper itemMapper;
    private final ItemImageMapper itemImageMapper;
    private final FileAssetMapper fileAssetMapper;
    private final UserMapper userMapper;
    private final PointsLedgerService pointsLedgerService;
    private final AdminAuditLogMapper adminAuditLogMapper;
    private final ReviewMapper reviewMapper;
    private final NotificationService notificationService;

    public OrderService(OrderMapper orderMapper,
                        OrderStatusLogMapper orderStatusLogMapper,
                        ItemMapper itemMapper,
                        ItemImageMapper itemImageMapper,
                        FileAssetMapper fileAssetMapper,
                         UserMapper userMapper,
                         PointsLedgerService pointsLedgerService,
                         AdminAuditLogMapper adminAuditLogMapper,
                         ReviewMapper reviewMapper,
                         NotificationService notificationService) {
        this.orderMapper = orderMapper;
        this.orderStatusLogMapper = orderStatusLogMapper;
        this.itemMapper = itemMapper;
        this.itemImageMapper = itemImageMapper;
        this.fileAssetMapper = fileAssetMapper;
        this.userMapper = userMapper;
        this.pointsLedgerService = pointsLedgerService;
        this.adminAuditLogMapper = adminAuditLogMapper;
        this.reviewMapper = reviewMapper;
        this.notificationService = notificationService;
    }

    @Transactional
    public OrderView create(Long buyerId, CreateOrderRequest request) {
        if (request == null || request.itemId() == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "请选择要购买的商品");
        }
        Item item = itemMapper.selectByIdForUpdate(request.itemId());
        if (item == null) {
            throw new BizException(HttpStatus.NOT_FOUND, "商品不存在");
        }
        if (item.getStatus() != ItemStatus.ON_SALE) {
            throw new BizException(HttpStatus.CONFLICT, "商品当前不可购买");
        }
        if (Objects.equals(item.getSellerId(), buyerId)) {
            throw new BizException(HttpStatus.BAD_REQUEST, "不能购买自己发布的商品");
        }
        User seller = userMapper.selectById(item.getSellerId());
        if (seller == null || seller.getStatus() != UserStatus.ACTIVE) {
            throw new BizException(HttpStatus.CONFLICT, "卖家账号当前不可交易");
        }
        User buyer = userMapper.selectById(buyerId);
        if (buyer == null) {
            throw new BizException(HttpStatus.NOT_FOUND, "买家账号不存在");
        }

        LocalDateTime now = LocalDateTime.now();
        Order order = new Order();
        order.setOrderNo(newOrderNo());
        order.setBuyerId(buyerId);
        order.setSellerId(item.getSellerId());
        order.setItemId(item.getId());
        order.setAmount(item.getPricePoints().longValue());
        order.setStatus(OrderStatus.CREATED);
        order.setCreatedAt(now);
        order.setUpdatedAt(now);
        orderMapper.insert(order);

        item.setStatus(ItemStatus.RESERVED);
        item.setUpdatedAt(now);
        itemMapper.updateById(item);
        addLog(order.getId(), null, OrderStatus.CREATED, buyerId, "CREATE", "创建订单，等待买家支付", now);
        return toView(order, buyerId);
    }

    @Transactional
    public OrderView pay(Long buyerId, Long orderId) {
        Order order = requireLockedOrder(orderId);
        requireBuyer(order, buyerId);
        if (order.getStatus() != OrderStatus.CREATED) {
            throw new BizException(HttpStatus.CONFLICT, "当前订单状态不可支付");
        }
        LocalDateTime now = LocalDateTime.now();
        if (!order.getCreatedAt().plusMinutes(UNPAID_TIMEOUT_MINUTES).isAfter(now)) {
            throw new BizException(HttpStatus.CONFLICT, "订单已超时，请重新下单");
        }
        long amount = order.getAmount();
        pointsLedgerService.post("ORDER_PAY:" + order.getId(), PointsTransactionType.ORDER_PAY, amount,
                "ORDER", order.getId(), "订单支付：模拟积分进入平台托管",
                List.of(new Posting(PointsOwnerType.USER, buyerId, PointsBucket.AVAILABLE, -amount),
                        new Posting(PointsOwnerType.PLATFORM, 0L, PointsBucket.ESCROW, amount)));
        order.setStatus(OrderStatus.PAID);
        order.setPaidAt(now);
        order.setUpdatedAt(now);
        orderMapper.updateById(order);
        addLog(order.getId(), OrderStatus.CREATED, OrderStatus.PAID, buyerId, "PAY",
                "买家支付模拟积分，积分进入平台托管", now);
        notificationService.send(order.getSellerId(), NotificationType.ORDER_PAID,
                "买家已支付订单",
                "订单 " + order.getOrderNo() + " 已支付，模拟积分 " + amount + " 已进入平台托管，请及时交付。",
                "/orders?role=seller&id=" + order.getId());
        return toView(order, buyerId);
    }

    @Transactional
    public OrderView cancelUnpaid(Long buyerId, Long orderId) {
        Order order = requireLockedOrder(orderId);
        requireBuyer(order, buyerId);
        if (order.getStatus() != OrderStatus.CREATED) {
            throw new BizException(HttpStatus.CONFLICT, "只有待支付订单可以取消");
        }
        cancelOrder(order, buyerId, "CANCEL", "买家取消订单", "买家取消订单", LocalDateTime.now());
        return toView(order, buyerId);
    }

    @Transactional
    public OrderView deliver(Long sellerId, Long orderId) {
        Order order = requireLockedOrder(orderId);
        requireSeller(order, sellerId);
        if (order.getStatus() != OrderStatus.PAID) {
            throw new BizException(HttpStatus.CONFLICT, "只有已支付订单可以标记交付");
        }
        LocalDateTime now = LocalDateTime.now();
        order.setStatus(OrderStatus.DELIVERED);
        order.setDeliveredAt(now);
        order.setUpdatedAt(now);
        orderMapper.updateById(order);
        addLog(order.getId(), OrderStatus.PAID, OrderStatus.DELIVERED, sellerId, "DELIVER",
                "卖家标记已交付", now);
        notificationService.send(order.getBuyerId(), NotificationType.ORDER_DELIVERED,
                "卖家已标记交付",
                "订单 " + order.getOrderNo() + " 已标记为已交付，请核对物品后确认收货。",
                "/orders?id=" + order.getId());
        return toView(order, sellerId);
    }

    @Transactional
    public OrderView confirm(Long buyerId, Long orderId) {
        Order order = requireLockedOrder(orderId);
        requireBuyer(order, buyerId);
        if (order.getStatus() != OrderStatus.DELIVERED) {
            throw new BizException(HttpStatus.CONFLICT, "只有已交付订单可以确认收货");
        }
        completeOrder(order, buyerId, "CONFIRM", "买家确认收货，托管积分结算给卖家");
        return toView(order, buyerId);
    }

    @Transactional
    public OrderView requestRefund(Long buyerId, Long orderId, RefundRequest request) {
        Order order = requireLockedOrder(orderId);
        requireBuyer(order, buyerId);
        if (order.getStatus() != OrderStatus.PAID && order.getStatus() != OrderStatus.DELIVERED) {
            throw new BizException(HttpStatus.CONFLICT, "当前订单状态不可申请退款");
        }
        String reason = requireReason(request == null ? null : request.reason(),
                "请填写退款申请原因", "退款申请原因不能超过 300 个字符");
        OrderStatus from = order.getStatus();
        LocalDateTime now = LocalDateTime.now();
        orderMapper.update(null, Wrappers.<Order>lambdaUpdate()
                .eq(Order::getId, order.getId())
                .set(Order::getStatus, OrderStatus.REFUNDING)
                .set(Order::getRefundReason, reason)
                .set(Order::getRefundReviewNote, null)
                .set(Order::getUpdatedAt, now));
        order.setStatus(OrderStatus.REFUNDING);
        order.setRefundReason(reason);
        order.setRefundReviewNote(null);
        order.setUpdatedAt(now);
        addLog(order.getId(), from, OrderStatus.REFUNDING, buyerId, "REFUND_REQUEST", reason, now);
        notificationService.send(order.getSellerId(), NotificationType.ORDER_REFUND_REQUESTED,
                "买家申请退款",
                "订单 " + order.getOrderNo() + " 有新的退款申请，请及时审核。原因：" + reason,
                "/orders?role=seller&id=" + order.getId());
        return toView(order, buyerId);
    }

    @Transactional
    public OrderView reviewRefundBySeller(Long sellerId, Long orderId, RefundReviewRequest request) {
        Order order = requireLockedOrder(orderId);
        requireSeller(order, sellerId);
        return reviewRefund(order, sellerId, request, false);
    }

    @Transactional
    public OrderView reviewRefundByAdmin(Long adminId, Long orderId, RefundReviewRequest request) {
        Order order = requireLockedOrder(orderId);
        if (Objects.equals(adminId, order.getBuyerId()) || Objects.equals(adminId, order.getSellerId())) {
            throw new BizException(HttpStatus.FORBIDDEN, "不能审核自己参与交易的订单");
        }
        return reviewRefund(order, adminId, request, true);
    }

    public PageResult<OrderView> listMine(Long userId, String role, OrderStatus status, long page, long size) {
        String normalizedRole = role == null || role.isBlank() ? "buyer" : role.trim().toLowerCase();
        if (!"buyer".equals(normalizedRole) && !"seller".equals(normalizedRole)) {
            throw new BizException(HttpStatus.BAD_REQUEST, "订单角色只能是 buyer 或 seller");
        }
        long safePage = Math.max(1, page);
        long safeSize = Math.min(Math.max(1, size), MAX_PAGE_SIZE);
        LambdaQueryWrapper<Order> query = Wrappers.<Order>lambdaQuery();
        if ("buyer".equals(normalizedRole)) {
            query.eq(Order::getBuyerId, userId);
        } else {
            query.eq(Order::getSellerId, userId);
        }
        if (status != null) {
            query.eq(Order::getStatus, status);
        }
        query.orderByDesc(Order::getCreatedAt).orderByDesc(Order::getId);
        Page<Order> result = orderMapper.selectPage(new Page<>(safePage, safeSize), query);
        List<OrderView> views = result.getRecords().stream().map(order -> toView(order, userId)).toList();
        return PageResult.of(views, safePage, safeSize, result.getTotal());
    }

    public PageResult<OrderView> listAdmin(Long adminId, OrderStatus status, String keyword, long page, long size) {
        long safePage = Math.max(1, page);
        long safeSize = Math.min(Math.max(1, size), MAX_PAGE_SIZE);
        LambdaQueryWrapper<Order> query = Wrappers.<Order>lambdaQuery();
        if (status != null) {
            query.eq(Order::getStatus, status);
        }
        if (StringUtils.hasText(keyword)) {
            query.like(Order::getOrderNo, keyword.trim());
        }
        query.orderByDesc(Order::getCreatedAt).orderByDesc(Order::getId);
        Page<Order> result = orderMapper.selectPage(new Page<>(safePage, safeSize), query);
        List<OrderView> views = result.getRecords().stream().map(order -> toView(order, adminId)).toList();
        return PageResult.of(views, safePage, safeSize, result.getTotal());
    }

    public OrderView getDetail(Long orderId, Long viewerId, boolean admin) {
        Order order = orderId == null ? null : orderMapper.selectById(orderId);
        if (order == null) {
            throw new BizException(HttpStatus.NOT_FOUND, ORDER_NOT_FOUND);
        }
        boolean participant = viewerId != null
                && (viewerId.equals(order.getBuyerId()) || viewerId.equals(order.getSellerId()));
        if (!admin && !participant) {
            throw new BizException(HttpStatus.FORBIDDEN, "无权查看该订单");
        }
        return toView(order, viewerId);
    }

    /**
     * 系统任务：取消超过 15 分钟仍未支付的订单并释放商品。
     */
    @Transactional
    public void expireUnpaidOrders() {
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(UNPAID_TIMEOUT_MINUTES);
        List<Order> candidates = orderMapper.selectList(Wrappers.<Order>lambdaQuery()
                .eq(Order::getStatus, OrderStatus.CREATED)
                .lt(Order::getCreatedAt, cutoff));
        for (Order candidate : candidates) {
            Order order = orderMapper.selectByIdForUpdate(candidate.getId());
            if (order == null || order.getStatus() != OrderStatus.CREATED) {
                continue;
            }
            if (!order.getCreatedAt().isBefore(cutoff)) {
                continue;
            }
            cancelOrder(order, null, "TIMEOUT_CANCEL", "超时未支付，系统自动取消",
                    "超时未支付，系统自动取消", LocalDateTime.now());
        }
    }

    /**
     * 系统任务：已交付满 7 天且仍在已交付状态的订单自动确认收货并结算。
     */
    @Transactional
    public void autoConfirmDeliveredOrders() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(AUTO_CONFIRM_DAYS);
        List<Order> candidates = orderMapper.selectList(Wrappers.<Order>lambdaQuery()
                .eq(Order::getStatus, OrderStatus.DELIVERED)
                .lt(Order::getDeliveredAt, cutoff));
        for (Order candidate : candidates) {
            Order order = orderMapper.selectByIdForUpdate(candidate.getId());
            if (order == null || order.getStatus() != OrderStatus.DELIVERED) {
                continue;
            }
            if (order.getDeliveredAt() == null || !order.getDeliveredAt().isBefore(cutoff)) {
                continue;
            }
            completeOrder(order, null, "AUTO_CONFIRM", "交付满 7 天，系统自动确认收货并结算");
        }
    }

    private OrderView reviewRefund(Order order, Long actorId, RefundReviewRequest request, boolean admin) {
        if (order.getStatus() != OrderStatus.REFUNDING) {
            throw new BizException(HttpStatus.CONFLICT, "当前订单没有待处理的退款申请");
        }
        if (request == null || request.decision() == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "请选择审核结果");
        }
        boolean approved = request.decision() == ReviewDecision.APPROVE;
        String rawReason = request.reason() == null ? "" : request.reason().trim();
        if (!approved && rawReason.isEmpty()) {
            throw new BizException(HttpStatus.BAD_REQUEST, "驳回退款申请时必须填写原因");
        }
        if (rawReason.length() > 300) {
            throw new BizException(HttpStatus.BAD_REQUEST, "审核说明不能超过 300 个字符");
        }

        OrderStatus from = OrderStatus.REFUNDING;
        LocalDateTime now = LocalDateTime.now();
        if (approved) {
            long amount = order.getAmount();
            pointsLedgerService.post("ORDER_REFUND:" + order.getId(), PointsTransactionType.ORDER_REFUND, amount,
                    "ORDER", order.getId(), "订单退款：托管积分退回买家",
                    List.of(new Posting(PointsOwnerType.PLATFORM, 0L, PointsBucket.ESCROW, -amount),
                            new Posting(PointsOwnerType.USER, order.getBuyerId(), PointsBucket.AVAILABLE, amount)));
            order.setStatus(OrderStatus.REFUNDED);
            order.setRefundReviewNote(rawReason.isEmpty() ? null : rawReason);
            order.setRefundedAt(now);
            order.setUpdatedAt(now);
            orderMapper.updateById(order);
            Item item = itemMapper.selectByIdForUpdate(order.getItemId());
            if (item != null && item.getStatus() == ItemStatus.RESERVED) {
                item.setStatus(ItemStatus.ON_SALE);
                item.setUpdatedAt(now);
                itemMapper.updateById(item);
            }
        } else {
            OrderStatus revert = order.getDeliveredAt() != null ? OrderStatus.DELIVERED : OrderStatus.PAID;
            order.setStatus(revert);
            order.setRefundReviewNote(rawReason);
            order.setUpdatedAt(now);
            orderMapper.updateById(order);
        }
        String action = (admin ? "ADMIN_" : "") + (approved ? "REFUND_APPROVE" : "REFUND_REJECT");
        String note = approved && rawReason.isEmpty() ? "同意退款申请" : rawReason;
        addLog(order.getId(), from, order.getStatus(), actorId, action, note, now);

        if (admin) {
            AdminAuditLog audit = new AdminAuditLog();
            audit.setAdminId(actorId);
            audit.setActionType("ORDER_REFUND_REVIEW");
            audit.setTargetType("ORDER");
            audit.setTargetId(order.getId());
            audit.setDetail(approved ? "APPROVE" : "REJECT: " + rawReason);
            audit.setCreatedAt(now);
            adminAuditLogMapper.insert(audit);
        }
        String reviewerLabel = admin ? "管理员" : "卖家";
        notificationService.send(order.getBuyerId(),
                approved ? NotificationType.ORDER_REFUND_APPROVED : NotificationType.ORDER_REFUND_REJECTED,
                approved ? "退款申请已通过" : "退款申请被驳回",
                approved
                        ? reviewerLabel + "已同意订单 " + order.getOrderNo() + " 的退款申请，托管积分已退回你的可用余额。"
                        : reviewerLabel + "已驳回订单 " + order.getOrderNo() + " 的退款申请。原因：" + rawReason,
                "/orders?id=" + order.getId());
        return toView(order, actorId);
    }

    private void completeOrder(Order order, Long operatorId, String action, String note) {
        if (order.getStatus() != OrderStatus.DELIVERED) {
            throw new BizException(HttpStatus.CONFLICT, "只有已交付订单可以确认收货");
        }
        long amount = order.getAmount();
        pointsLedgerService.post("ORDER_SETTLE:" + order.getId(), PointsTransactionType.ORDER_SETTLE, amount,
                "ORDER", order.getId(), "订单完成：托管积分结算给卖家",
                List.of(new Posting(PointsOwnerType.PLATFORM, 0L, PointsBucket.ESCROW, -amount),
                        new Posting(PointsOwnerType.USER, order.getSellerId(), PointsBucket.AVAILABLE, amount)));
        LocalDateTime now = LocalDateTime.now();
        order.setStatus(OrderStatus.COMPLETED);
        order.setCompletedAt(now);
        order.setUpdatedAt(now);
        orderMapper.updateById(order);
        lockAndMarkItemSold(order.getItemId(), now);
        addLog(order.getId(), OrderStatus.DELIVERED, OrderStatus.COMPLETED, operatorId, action, note, now);
        String completedContent = "订单 " + order.getOrderNo() + " 已完成，模拟积分 " + amount + " 已结算给卖家。";
        notificationService.send(order.getBuyerId(), NotificationType.ORDER_COMPLETED,
                "订单已完成", completedContent, "/orders?id=" + order.getId());
        notificationService.send(order.getSellerId(), NotificationType.ORDER_COMPLETED,
                "订单已完成", completedContent, "/orders?role=seller&id=" + order.getId());
    }

    private void cancelOrder(Order order, Long operatorId, String action, String note, String cancelReason,
                             LocalDateTime now) {
        OrderStatus from = order.getStatus();
        order.setStatus(OrderStatus.CANCELLED);
        order.setCancelReason(cancelReason);
        order.setCancelledAt(now);
        order.setUpdatedAt(now);
        orderMapper.updateById(order);
        Item item = itemMapper.selectByIdForUpdate(order.getItemId());
        if (item != null && item.getStatus() == ItemStatus.RESERVED) {
            item.setStatus(ItemStatus.ON_SALE);
            item.setUpdatedAt(now);
            itemMapper.updateById(item);
        }
        addLog(order.getId(), from, OrderStatus.CANCELLED, operatorId, action, note, now);
        if (operatorId == null) {
            notificationService.send(order.getBuyerId(), NotificationType.ORDER_AUTO_CANCEL,
                    "订单已超时取消",
                    "订单 " + order.getOrderNo() + " 超时未支付，已自动取消，商品已恢复在售。",
                    "/orders?id=" + order.getId());
        }
    }

    private void lockAndMarkItemSold(Long itemId, LocalDateTime now) {
        Item item = itemMapper.selectByIdForUpdate(itemId);
        if (item != null && item.getStatus() != ItemStatus.DELETED) {
            item.setStatus(ItemStatus.SOLD);
            item.setUpdatedAt(now);
            itemMapper.updateById(item);
        }
    }

    private Order requireLockedOrder(Long orderId) {
        Order order = orderId == null ? null : orderMapper.selectByIdForUpdate(orderId);
        if (order == null) {
            throw new BizException(HttpStatus.NOT_FOUND, ORDER_NOT_FOUND);
        }
        return order;
    }

    private void requireBuyer(Order order, Long userId) {
        if (!Objects.equals(order.getBuyerId(), userId)) {
            throw new BizException(HttpStatus.FORBIDDEN, "无权操作该订单");
        }
    }

    private void requireSeller(Order order, Long userId) {
        if (!Objects.equals(order.getSellerId(), userId)) {
            throw new BizException(HttpStatus.FORBIDDEN, "无权操作该订单");
        }
    }

    private String requireReason(String value, String emptyMessage, String tooLongMessage) {
        String reason = value == null ? "" : value.trim();
        if (reason.isEmpty()) {
            throw new BizException(HttpStatus.BAD_REQUEST, emptyMessage);
        }
        if (reason.length() > 300) {
            throw new BizException(HttpStatus.BAD_REQUEST, tooLongMessage);
        }
        return reason;
    }

    private void addLog(Long orderId, OrderStatus fromStatus, OrderStatus toStatus, Long operatorId,
                        String action, String note, LocalDateTime now) {
        OrderStatusLog log = new OrderStatusLog();
        log.setOrderId(orderId);
        log.setFromStatus(fromStatus);
        log.setToStatus(toStatus);
        log.setOperatorId(operatorId);
        log.setAction(action);
        log.setNote(note);
        log.setCreatedAt(now);
        orderStatusLogMapper.insert(log);
    }

    private OrderView toView(Order order, Long viewerId) {
        Item item = itemMapper.selectById(order.getItemId());
        User buyer = userMapper.selectById(order.getBuyerId());
        User seller = userMapper.selectById(order.getSellerId());

        String coverUrl = null;
        if (item != null) {
            List<ItemImage> images = itemImageMapper.selectList(Wrappers.<ItemImage>lambdaQuery()
                    .eq(ItemImage::getItemId, item.getId())
                    .orderByAsc(ItemImage::getSortOrder)
                    .orderByAsc(ItemImage::getId)
                    .last("LIMIT 1"));
            if (!images.isEmpty()) {
                FileAsset asset = fileAssetMapper.selectById(images.get(0).getFileAssetId());
                if (asset != null) {
                    coverUrl = "/uploads/" + asset.getStorageKey();
                }
            }
        }

        boolean participant = viewerId != null
                && (viewerId.equals(order.getBuyerId()) || viewerId.equals(order.getSellerId()));
        boolean contactsVisible = participant && switch (order.getStatus()) {
            case PAID, DELIVERED, REFUNDING, COMPLETED -> true;
            default -> false;
        };
        ContactView buyerContact = contactsVisible ? contactOf(buyer) : null;
        ContactView sellerContact = contactsVisible ? contactOf(seller) : null;

        List<OrderStatusLog> logs = orderStatusLogMapper.selectList(Wrappers.<OrderStatusLog>lambdaQuery()
                .eq(OrderStatusLog::getOrderId, order.getId())
                .orderByAsc(OrderStatusLog::getId));
        List<OrderLogView> logViews = logs.stream()
                .map(log -> new OrderLogView(log.getId(), log.getFromStatus(), log.getToStatus(),
                        log.getOperatorId(), log.getAction(), log.getNote(), log.getCreatedAt()))
                .toList();

        boolean buyerReviewed = reviewMapper.selectCount(Wrappers.<Review>lambdaQuery()
                .eq(Review::getOrderId, order.getId())
                .eq(Review::getReviewerId, order.getBuyerId())) > 0;
        boolean sellerReviewed = reviewMapper.selectCount(Wrappers.<Review>lambdaQuery()
                .eq(Review::getOrderId, order.getId())
                .eq(Review::getReviewerId, order.getSellerId())) > 0;
        return new OrderView(order.getId(), order.getOrderNo(), order.getItemId(),
                item == null ? null : item.getTitle(), coverUrl,
                order.getBuyerId(), buyer == null ? null : buyer.getNickname(),
                order.getSellerId(), seller == null ? null : seller.getNickname(),
                order.getAmount(), order.getStatus(), order.getCancelReason(), order.getRefundReason(),
                order.getRefundReviewNote(), buyerContact, sellerContact,
                order.getCreatedAt(), order.getPaidAt(), order.getDeliveredAt(), order.getCompletedAt(),
                order.getCancelledAt(), order.getRefundedAt(), order.getUpdatedAt(), logViews,
                buyerReviewed, sellerReviewed);
    }

    private ContactView contactOf(User user) {
        if (user == null) {
            return null;
        }
        if (!StringUtils.hasText(user.getContactWechat())
                && !StringUtils.hasText(user.getContactQq())
                && !StringUtils.hasText(user.getContactPhone())) {
            return null;
        }
        return new ContactView(user.getContactWechat(), user.getContactQq(), user.getContactPhone());
    }

    private String newOrderNo() {
        return "OD" + UUID.randomUUID().toString().replace("-", "").toUpperCase();
    }
}
