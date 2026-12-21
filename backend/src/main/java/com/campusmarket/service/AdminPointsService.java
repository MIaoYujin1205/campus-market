package com.campusmarket.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusmarket.common.BizException;
import com.campusmarket.common.PageResult;
import com.campusmarket.config.AppProperties;
import com.campusmarket.domain.AdminAuditLog;
import com.campusmarket.domain.NotificationType;
import com.campusmarket.domain.PointsBucket;
import com.campusmarket.domain.PointsOwnerType;
import com.campusmarket.domain.PointsRequestStatus;
import com.campusmarket.domain.PointsTransactionType;
import com.campusmarket.domain.RechargeRequest;
import com.campusmarket.domain.ReviewDecision;
import com.campusmarket.domain.User;
import com.campusmarket.domain.WithdrawRequest;
import com.campusmarket.dto.PointsDtos.PointsRequestView;
import com.campusmarket.dto.PointsDtos.ReviewRequest;
import com.campusmarket.mapper.AdminAuditLogMapper;
import com.campusmarket.mapper.RechargeRequestMapper;
import com.campusmarket.mapper.UserMapper;
import com.campusmarket.mapper.WithdrawRequestMapper;

/**
 * 管理员审核模拟充值和模拟提现申请；写入真实业务状态与对应积分交易。
 * 这里的所有操作都只产生模拟积分，不触发任何真实扣款或打款。
 */
@Service
public class AdminPointsService {

    private final RechargeRequestMapper rechargeRequestMapper;
    private final WithdrawRequestMapper withdrawRequestMapper;
    private final UserMapper userMapper;
    private final PointsLedgerService ledgerService;
    private final PointsService pointsService;
    private final AdminAuditLogMapper auditLogMapper;
    private final AppProperties appProperties;
    private final NotificationService notificationService;

    public AdminPointsService(
            RechargeRequestMapper rechargeRequestMapper,
            WithdrawRequestMapper withdrawRequestMapper,
            UserMapper userMapper,
            PointsLedgerService ledgerService,
            PointsService pointsService,
            AdminAuditLogMapper auditLogMapper,
            AppProperties appProperties,
            NotificationService notificationService
    ) {
        this.rechargeRequestMapper = rechargeRequestMapper;
        this.withdrawRequestMapper = withdrawRequestMapper;
        this.userMapper = userMapper;
        this.ledgerService = ledgerService;
        this.pointsService = pointsService;
        this.auditLogMapper = auditLogMapper;
        this.appProperties = appProperties;
        this.notificationService = notificationService;
    }

    public PageResult<PointsRequestView> listRecharges(
            PointsRequestStatus status, String keyword, long page, long size) {
        long current = Math.max(1L, page);
        long pageSize = clampSize(size, 20L, 100L);
        LambdaQueryWrapper<RechargeRequest> wrapper = new LambdaQueryWrapper<>();
        if (status != null) {
            wrapper.eq(RechargeRequest::getStatus, status);
        }
        List<Long> userIds = matchUserIds(keyword);
        if (userIds != null) {
            if (userIds.isEmpty()) {
                return new PageResult<>(List.of(), current, pageSize, 0L);
            }
            wrapper.in(RechargeRequest::getUserId, userIds);
        }
        wrapper.orderByDesc(RechargeRequest::getCreatedAt).orderByDesc(RechargeRequest::getId);
        IPage<RechargeRequest> result = rechargeRequestMapper.selectPage(new Page<>(current, pageSize), wrapper);
        List<PointsRequestView> rows = result.getRecords().stream().map(pointsService::toRechargeView).toList();
        return new PageResult<>(rows, current, pageSize, result.getTotal());
    }

    public PageResult<PointsRequestView> listWithdrawals(
            PointsRequestStatus status, String keyword, long page, long size) {
        long current = Math.max(1L, page);
        long pageSize = clampSize(size, 20L, 100L);
        LambdaQueryWrapper<WithdrawRequest> wrapper = new LambdaQueryWrapper<>();
        if (status != null) {
            wrapper.eq(WithdrawRequest::getStatus, status);
        }
        List<Long> userIds = matchUserIds(keyword);
        if (userIds != null) {
            if (userIds.isEmpty()) {
                return new PageResult<>(List.of(), current, pageSize, 0L);
            }
            wrapper.in(WithdrawRequest::getUserId, userIds);
        }
        wrapper.orderByDesc(WithdrawRequest::getCreatedAt).orderByDesc(WithdrawRequest::getId);
        IPage<WithdrawRequest> result = withdrawRequestMapper.selectPage(new Page<>(current, pageSize), wrapper);
        List<PointsRequestView> rows = result.getRecords().stream().map(pointsService::toWithdrawView).toList();
        return new PageResult<>(rows, current, pageSize, result.getTotal());
    }

    @Transactional
    public PointsRequestView reviewRecharge(Long adminId, Long requestId, ReviewRequest request) {
        requireDemoMode();
        RechargeRequest recharge = rechargeRequestMapper.selectByIdForUpdate(requestId);
        if (recharge == null) {
            throw new BizException(HttpStatus.NOT_FOUND, "充值申请不存在");
        }
        if (recharge.getUserId().equals(adminId)) {
            throw new BizException(HttpStatus.FORBIDDEN, "不能审核自己的充值申请");
        }
        if (recharge.getStatus() != PointsRequestStatus.PENDING) {
            throw new BizException(HttpStatus.CONFLICT, "该充值申请已处理");
        }
        boolean approved = requireDecision(request) == ReviewDecision.APPROVE;
        String reason = approved ? null : rejectReason(request);
        if (approved) {
            ledgerService.post(
                    "RECHARGE_REQUEST:" + recharge.getId(),
                    PointsTransactionType.RECHARGE,
                    recharge.getAmount(),
                    "RECHARGE_REQUEST",
                    recharge.getId(),
                    "模拟充值审核通过（演示）",
                    List.of(
                            new PointsLedgerService.Posting(
                                    PointsOwnerType.PLATFORM, 0L, PointsBucket.ISSUE, -recharge.getAmount()),
                            new PointsLedgerService.Posting(
                                    PointsOwnerType.USER, recharge.getUserId(), PointsBucket.AVAILABLE, recharge.getAmount())
                    ));
        }
        finishRecharge(recharge, adminId, approved, reason);
        writeAudit(adminId, "RECHARGE_REVIEW", "RECHARGE_REQUEST", recharge.getId(),
                approved ? "APPROVE" : "REJECT: " + reason);
        notificationService.send(recharge.getUserId(),
                approved ? NotificationType.RECHARGE_APPROVED : NotificationType.RECHARGE_REJECTED,
                approved ? "模拟充值申请已通过" : "模拟充值申请被驳回",
                approved
                        ? "你申请的模拟充值 " + recharge.getAmount() + " 积分已到账（演示用途，不产生真实扣款）。"
                        : "你申请的模拟充值 " + recharge.getAmount() + " 积分被驳回，原因：" + reason,
                "/points");
        return pointsService.toRechargeView(recharge);
    }

    @Transactional
    public PointsRequestView reviewWithdrawal(Long adminId, Long requestId, ReviewRequest request) {
        requireDemoMode();
        WithdrawRequest withdrawal = withdrawRequestMapper.selectByIdForUpdate(requestId);
        if (withdrawal == null) {
            throw new BizException(HttpStatus.NOT_FOUND, "提现申请不存在");
        }
        if (withdrawal.getUserId().equals(adminId)) {
            throw new BizException(HttpStatus.FORBIDDEN, "不能审核自己的提现申请");
        }
        if (withdrawal.getStatus() != PointsRequestStatus.PENDING) {
            throw new BizException(HttpStatus.CONFLICT, "该提现申请已处理");
        }
        boolean approved = requireDecision(request) == ReviewDecision.APPROVE;
        String reason = approved ? null : rejectReason(request);
        if (approved) {
            if (!pointsService.withdrawalQuota(withdrawal.getUserId())
                    .coversFreeze(withdrawal.getId(), withdrawal.getAmount())) {
                throw new BizException(HttpStatus.CONFLICT, "冻结时可提现销售所得不足，请驳回申请并解冻积分");
            }
            ledgerService.post(
                    "WITHDRAW_REQUEST:" + withdrawal.getId() + ":SETTLE",
                    PointsTransactionType.WITHDRAW_SETTLE,
                    withdrawal.getAmount(),
                    "WITHDRAW_REQUEST",
                    withdrawal.getId(),
                    "模拟提现审核通过（演示）",
                    List.of(
                            new PointsLedgerService.Posting(
                                    PointsOwnerType.USER, withdrawal.getUserId(), PointsBucket.FROZEN, -withdrawal.getAmount()),
                            new PointsLedgerService.Posting(
                                    PointsOwnerType.PLATFORM, 0L, PointsBucket.ISSUE, withdrawal.getAmount())
                    ));
        } else {
            ledgerService.post(
                    "WITHDRAW_REQUEST:" + withdrawal.getId() + ":UNFREEZE",
                    PointsTransactionType.WITHDRAW_UNFREEZE,
                    withdrawal.getAmount(),
                    "WITHDRAW_REQUEST",
                    withdrawal.getId(),
                    "模拟提现驳回后解冻（演示）",
                    List.of(
                            new PointsLedgerService.Posting(
                                    PointsOwnerType.USER, withdrawal.getUserId(), PointsBucket.FROZEN, -withdrawal.getAmount()),
                            new PointsLedgerService.Posting(
                                    PointsOwnerType.USER, withdrawal.getUserId(), PointsBucket.AVAILABLE, withdrawal.getAmount())
                    ));
        }
        finishWithdrawal(withdrawal, adminId, approved, reason);
        writeAudit(adminId, "WITHDRAW_REVIEW", "WITHDRAW_REQUEST", withdrawal.getId(),
                approved ? "APPROVE" : "REJECT: " + reason);
        notificationService.send(withdrawal.getUserId(),
                approved ? NotificationType.WITHDRAW_APPROVED : NotificationType.WITHDRAW_REJECTED,
                approved ? "模拟提现申请已通过" : "模拟提现申请被驳回",
                approved
                        ? "你申请的 " + withdrawal.getAmount() + " 积分模拟提现已通过审核（演示用途，不产生真实打款）。"
                        : "你申请的 " + withdrawal.getAmount() + " 积分模拟提现被驳回，原因：" + reason,
                "/points");
        return pointsService.toWithdrawView(withdrawal);
    }

    private void finishRecharge(RechargeRequest recharge, Long adminId, boolean approved, String reason) {
        recharge.setStatus(approved ? PointsRequestStatus.APPROVED : PointsRequestStatus.REJECTED);
        recharge.setRejectReason(reason);
        recharge.setReviewedBy(adminId);
        recharge.setReviewedAt(LocalDateTime.now());
        rechargeRequestMapper.updateById(recharge);
    }

    private void finishWithdrawal(WithdrawRequest withdrawal, Long adminId, boolean approved, String reason) {
        withdrawal.setStatus(approved ? PointsRequestStatus.APPROVED : PointsRequestStatus.REJECTED);
        withdrawal.setRejectReason(reason);
        withdrawal.setReviewedBy(adminId);
        withdrawal.setReviewedAt(LocalDateTime.now());
        withdrawRequestMapper.updateById(withdrawal);
    }

    private void writeAudit(Long adminId, String actionType, String targetType, Long targetId, String detail) {
        AdminAuditLog audit = new AdminAuditLog();
        audit.setAdminId(adminId);
        audit.setActionType(actionType);
        audit.setTargetType(targetType);
        audit.setTargetId(targetId);
        audit.setDetail(detail);
        audit.setCreatedAt(LocalDateTime.now());
        auditLogMapper.insert(audit);
    }

    private ReviewDecision requireDecision(ReviewRequest request) {
        if (request == null || request.decision() == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "审核决定不能为空");
        }
        return request.decision();
    }

    private String rejectReason(ReviewRequest request) {
        if (!StringUtils.hasText(request.reason())) {
            throw new BizException(HttpStatus.BAD_REQUEST, "驳回时必须填写驳回原因");
        }
        String reason = request.reason().trim();
        if (reason.length() > 300) {
            throw new BizException(HttpStatus.BAD_REQUEST, "驳回原因不能超过 300 字");
        }
        return reason;
    }

    private void requireDemoMode() {
        if (!appProperties.demoMode()) {
            throw new BizException(HttpStatus.SERVICE_UNAVAILABLE, "模拟积分功能仅在演示模式下开放");
        }
    }

    private List<Long> matchUserIds(String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return null;
        }
        String trimmed = keyword.trim();
        List<User> users = userMapper.selectList(new LambdaQueryWrapper<User>()
                .and(wrapper -> wrapper.like(User::getNickname, trimmed).or().like(User::getEmail, trimmed)));
        return users.stream().map(User::getId).toList();
    }

    private long clampSize(long size, long defaultSize, long maxSize) {
        if (size <= 0L) {
            return defaultSize;
        }
        return Math.min(size, maxSize);
    }
}
