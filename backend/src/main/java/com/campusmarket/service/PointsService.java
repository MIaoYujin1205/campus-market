package com.campusmarket.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusmarket.common.BizException;
import com.campusmarket.common.PageResult;
import com.campusmarket.config.AppProperties;
import com.campusmarket.domain.PointsAccount;
import com.campusmarket.domain.PointsBucket;
import com.campusmarket.domain.PointsLedgerEntry;
import com.campusmarket.domain.PointsOwnerType;
import com.campusmarket.domain.PointsRequestStatus;
import com.campusmarket.domain.PointsTransaction;
import com.campusmarket.domain.PointsTransactionType;
import com.campusmarket.domain.RechargeRequest;
import com.campusmarket.domain.User;
import com.campusmarket.domain.WithdrawRequest;
import com.campusmarket.dto.PointsDtos.AmountRequest;
import com.campusmarket.dto.PointsDtos.LedgerEntryView;
import com.campusmarket.dto.PointsDtos.PointsRequestView;
import com.campusmarket.dto.PointsDtos.PointsSummaryView;
import com.campusmarket.dto.PointsDtos.PointsTransactionView;
import com.campusmarket.mapper.PointsAccountMapper;
import com.campusmarket.mapper.PointsLedgerEntryMapper;
import com.campusmarket.mapper.PointsTransactionMapper;
import com.campusmarket.mapper.RechargeRequestMapper;
import com.campusmarket.mapper.UserMapper;
import com.campusmarket.mapper.WithdrawRequestMapper;

/**
 * 面向用户的积分读取与模拟充值/提现申请。
 * 本类不改余额本身；真正记账统一交给 PointsLedgerService。
 */
@Service
public class PointsService {

    private static final long MAX_REQUEST_AMOUNT = 100_000L;
    private static final long MAX_PENDING_REQUESTS = 5L;

    private final PointsAccountMapper accountMapper;
    private final PointsAccountService accountService;
    private final PointsLedgerService ledgerService;
    private final PointsTransactionMapper transactionMapper;
    private final PointsLedgerEntryMapper entryMapper;
    private final RechargeRequestMapper rechargeRequestMapper;
    private final WithdrawRequestMapper withdrawRequestMapper;
    private final UserMapper userMapper;
    private final AppProperties appProperties;

    public PointsService(
            PointsAccountMapper accountMapper,
            PointsAccountService accountService,
            PointsLedgerService ledgerService,
            PointsTransactionMapper transactionMapper,
            PointsLedgerEntryMapper entryMapper,
            RechargeRequestMapper rechargeRequestMapper,
            WithdrawRequestMapper withdrawRequestMapper,
            UserMapper userMapper,
            AppProperties appProperties
    ) {
        this.accountMapper = accountMapper;
        this.accountService = accountService;
        this.ledgerService = ledgerService;
        this.transactionMapper = transactionMapper;
        this.entryMapper = entryMapper;
        this.rechargeRequestMapper = rechargeRequestMapper;
        this.withdrawRequestMapper = withdrawRequestMapper;
        this.userMapper = userMapper;
        this.appProperties = appProperties;
    }

    @Transactional
    public PointsSummaryView summary(Long userId) {
        accountService.ensureUserAccounts(userId);
        List<PointsAccount> accounts = userAccounts(userId);
        long available = 0L;
        long frozen = 0L;
        for (PointsAccount account : accounts) {
            if (account.getBucket() == PointsBucket.AVAILABLE) {
                available = account.getBalance();
            } else if (account.getBucket() == PointsBucket.FROZEN) {
                frozen = account.getBalance();
            }
        }
        long settledIncome = safeLong(entryMapper.selectSettledIncome(userId));
        long reserved = sumWithdrawAmounts(userId, Set.of(PointsRequestStatus.PENDING, PointsRequestStatus.APPROVED));
        long withdrawable = Math.min(available, Math.max(0L, settledIncome - reserved));
        long pendingRecharge = sumRechargeAmounts(userId);
        long pendingWithdraw = sumWithdrawAmounts(userId, Set.of(PointsRequestStatus.PENDING));
        return new PointsSummaryView(
                available, frozen, available + frozen, withdrawable, settledIncome,
                pendingRecharge, pendingWithdraw, appProperties.demoMode());
    }

    @Transactional
    public PageResult<PointsTransactionView> listTransactions(Long userId, long page, long size) {
        long current = Math.max(1L, page);
        long pageSize = clampSize(size, 12L, 100L);
        IPage<PointsTransaction> result = transactionMapper.selectUserTransactions(
                new Page<PointsTransaction>(current, pageSize), userId);

        accountService.ensureUserAccounts(userId);
        List<PointsAccount> accounts = userAccounts(userId);
        Map<Long, PointsBucket> bucketByAccount = new HashMap<>();
        for (PointsAccount account : accounts) {
            bucketByAccount.put(account.getId(), account.getBucket());
        }

        List<PointsTransaction> transactions = result.getRecords();
        List<PointsTransactionView> rows = new ArrayList<>();
        if (!transactions.isEmpty() && !bucketByAccount.isEmpty()) {
            List<Long> txIds = transactions.stream().map(PointsTransaction::getId).toList();
            List<PointsLedgerEntry> entries = entryMapper.selectList(
                    new LambdaQueryWrapper<PointsLedgerEntry>()
                            .in(PointsLedgerEntry::getTransactionId, txIds)
                            .in(PointsLedgerEntry::getAccountId, bucketByAccount.keySet())
                            .orderByAsc(PointsLedgerEntry::getId));
            Map<Long, List<LedgerEntryView>> entriesByTxn = new HashMap<>();
            for (PointsLedgerEntry entry : entries) {
                PointsBucket bucket = bucketByAccount.get(entry.getAccountId());
                entriesByTxn.computeIfAbsent(entry.getTransactionId(), key -> new ArrayList<>())
                        .add(new LedgerEntryView(bucket, entry.getAmount(), entry.getBalanceAfter()));
            }
            for (PointsTransaction tx : transactions) {
                rows.add(new PointsTransactionView(
                        tx.getId(), tx.getTxnNo(), tx.getTxnType(), tx.getAmount(), tx.getMemo(),
                        tx.getReferenceType(), tx.getReferenceId(), tx.getCreatedAt(),
                        entriesByTxn.getOrDefault(tx.getId(), List.of())));
            }
        }
        return new PageResult<>(rows, current, pageSize, result.getTotal());
    }

    public PageResult<PointsRequestView> listRecharges(Long userId, long page, long size) {
        long current = Math.max(1L, page);
        long pageSize = clampSize(size, 10L, 100L);
        Page<RechargeRequest> result = rechargeRequestMapper.selectPage(
                new Page<>(current, pageSize),
                new LambdaQueryWrapper<RechargeRequest>()
                        .eq(RechargeRequest::getUserId, userId)
                        .orderByDesc(RechargeRequest::getCreatedAt)
                        .orderByDesc(RechargeRequest::getId));
        List<PointsRequestView> rows = result.getRecords().stream().map(this::toRechargeView).toList();
        return new PageResult<>(rows, current, pageSize, result.getTotal());
    }

    public PageResult<PointsRequestView> listWithdrawals(Long userId, long page, long size) {
        long current = Math.max(1L, page);
        long pageSize = clampSize(size, 10L, 100L);
        Page<WithdrawRequest> result = withdrawRequestMapper.selectPage(
                new Page<>(current, pageSize),
                new LambdaQueryWrapper<WithdrawRequest>()
                        .eq(WithdrawRequest::getUserId, userId)
                        .orderByDesc(WithdrawRequest::getCreatedAt)
                        .orderByDesc(WithdrawRequest::getId));
        List<PointsRequestView> rows = result.getRecords().stream().map(this::toWithdrawView).toList();
        return new PageResult<>(rows, current, pageSize, result.getTotal());
    }

    @Transactional
    public PointsRequestView createRecharge(Long userId, AmountRequest request) {
        requireDemoMode();
        long amount = normalizedAmount(request);
        String clientRequestId = normalizedClientRequestId(request.clientRequestId());

        RechargeRequest existing = findRechargeByClientId(userId, clientRequestId);
        if (existing != null) {
            ensureSameAmount(existing.getAmount(), amount);
            return toRechargeView(existing);
        }
        ensurePendingLimitRecharge(userId);

        RechargeRequest recharge = new RechargeRequest();
        recharge.setUserId(userId);
        recharge.setAmount(amount);
        recharge.setStatus(PointsRequestStatus.PENDING);
        recharge.setClientRequestId(clientRequestId);
        recharge.setCreatedAt(LocalDateTime.now());
        rechargeRequestMapper.insert(recharge);
        return toRechargeView(recharge);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PointsRequestView createWithdrawal(Long userId, AmountRequest request) {
        requireDemoMode();
        long amount = normalizedAmount(request);
        String clientRequestId = normalizedClientRequestId(request.clientRequestId());

        // 创建提现申请会冻结积分，因此先锁可用账户；后续账本仍按自身规则锁账户。
        accountService.ensureUserAccounts(userId);
        PointsAccount availableAccount = accountService.lockAccount(
                PointsOwnerType.USER, userId, PointsBucket.AVAILABLE);

        WithdrawRequest existing = findWithdrawalByClientId(userId, clientRequestId);
        if (existing != null) {
            ensureSameAmount(existing.getAmount(), amount);
            return toWithdrawView(existing);
        }
        ensurePendingLimitWithdraw(userId);

        long settledIncome = safeLong(entryMapper.selectSettledIncome(userId));
        long reserved = sumWithdrawAmounts(userId,
                Set.of(PointsRequestStatus.PENDING, PointsRequestStatus.APPROVED));
        long withdrawableQuota = Math.max(0L, settledIncome - reserved);
        if (amount > withdrawableQuota) {
            throw new BizException(HttpStatus.BAD_REQUEST, "可提现积分不足；充值积分不可提现");
        }
        if (amount > availableAccount.getBalance()) {
            throw new BizException(HttpStatus.CONFLICT, "可用积分不足");
        }

        LocalDateTime now = LocalDateTime.now();
        WithdrawRequest withdrawal = new WithdrawRequest();
        withdrawal.setUserId(userId);
        withdrawal.setAmount(amount);
        withdrawal.setStatus(PointsRequestStatus.PENDING);
        withdrawal.setClientRequestId(clientRequestId);
        withdrawal.setCreatedAt(now);
        withdrawRequestMapper.insert(withdrawal);

        ledgerService.post(
                "WITHDRAW_REQUEST:" + withdrawal.getId() + ":FREEZE",
                PointsTransactionType.WITHDRAW_FREEZE,
                amount,
                "WITHDRAW_REQUEST",
                withdrawal.getId(),
                "模拟提现申请冻结",
                List.of(
                        new PointsLedgerService.Posting(PointsOwnerType.USER, userId, PointsBucket.AVAILABLE, -amount),
                        new PointsLedgerService.Posting(PointsOwnerType.USER, userId, PointsBucket.FROZEN, amount)
                ));
        return toWithdrawView(withdrawal);
    }

    public PointsRequestView toRechargeView(RechargeRequest request) {
        User user = request == null ? null : userMapper.selectById(request.getUserId());
        return new PointsRequestView(
                request.getId(), request.getUserId(),
                user == null ? null : user.getNickname(), user == null ? null : user.getEmail(),
                request.getAmount(), request.getStatus(), request.getRejectReason(),
                request.getReviewedBy(), request.getReviewedAt(), request.getCreatedAt());
    }

    public PointsRequestView toWithdrawView(WithdrawRequest request) {
        User user = request == null ? null : userMapper.selectById(request.getUserId());
        return new PointsRequestView(
                request.getId(), request.getUserId(),
                user == null ? null : user.getNickname(), user == null ? null : user.getEmail(),
                request.getAmount(), request.getStatus(), request.getRejectReason(),
                request.getReviewedBy(), request.getReviewedAt(), request.getCreatedAt());
    }

    private List<PointsAccount> userAccounts(Long userId) {
        return accountMapper.selectList(new LambdaQueryWrapper<PointsAccount>()
                .eq(PointsAccount::getOwnerType, PointsOwnerType.USER)
                .eq(PointsAccount::getOwnerId, userId));
    }

    private long sumRechargeAmounts(Long userId) {
        List<RechargeRequest> pending = rechargeRequestMapper.selectList(
                new LambdaQueryWrapper<RechargeRequest>()
                        .eq(RechargeRequest::getUserId, userId)
                        .eq(RechargeRequest::getStatus, PointsRequestStatus.PENDING));
        return pending.stream().mapToLong(RechargeRequest::getAmount).sum();
    }

    private long sumWithdrawAmounts(Long userId, Set<PointsRequestStatus> statuses) {
        List<WithdrawRequest> rows = withdrawRequestMapper.selectList(
                new LambdaQueryWrapper<WithdrawRequest>()
                        .eq(WithdrawRequest::getUserId, userId)
                        .in(WithdrawRequest::getStatus, statuses));
        return rows.stream().mapToLong(WithdrawRequest::getAmount).sum();
    }

    private void ensurePendingLimitRecharge(Long userId) {
        Long count = rechargeRequestMapper.selectCount(new LambdaQueryWrapper<RechargeRequest>()
                .eq(RechargeRequest::getUserId, userId)
                .eq(RechargeRequest::getStatus, PointsRequestStatus.PENDING));
        if (count != null && count >= MAX_PENDING_REQUESTS) {
            throw new BizException(HttpStatus.TOO_MANY_REQUESTS, "待审核的积分申请过多，请稍后再试");
        }
    }

    private void ensurePendingLimitWithdraw(Long userId) {
        Long count = withdrawRequestMapper.selectCount(new LambdaQueryWrapper<WithdrawRequest>()
                .eq(WithdrawRequest::getUserId, userId)
                .eq(WithdrawRequest::getStatus, PointsRequestStatus.PENDING));
        if (count != null && count >= MAX_PENDING_REQUESTS) {
            throw new BizException(HttpStatus.TOO_MANY_REQUESTS, "待审核的积分申请过多，请稍后再试");
        }
    }

    private RechargeRequest findRechargeByClientId(Long userId, String clientRequestId) {
        if (clientRequestId == null) {
            return null;
        }
        return rechargeRequestMapper.selectOne(new LambdaQueryWrapper<RechargeRequest>()
                .eq(RechargeRequest::getUserId, userId)
                .eq(RechargeRequest::getClientRequestId, clientRequestId));
    }

    private WithdrawRequest findWithdrawalByClientId(Long userId, String clientRequestId) {
        if (clientRequestId == null) {
            return null;
        }
        return withdrawRequestMapper.selectOne(new LambdaQueryWrapper<WithdrawRequest>()
                .eq(WithdrawRequest::getUserId, userId)
                .eq(WithdrawRequest::getClientRequestId, clientRequestId));
    }

    private void ensureSameAmount(long existingAmount, long requestedAmount) {
        if (existingAmount != requestedAmount) {
            throw new BizException(HttpStatus.CONFLICT, "同一请求编号不能用于不同金额的申请");
        }
    }

    private long normalizedAmount(AmountRequest request) {
        if (request == null || request.amount() == null
                || request.amount() < 1L || request.amount() > MAX_REQUEST_AMOUNT) {
            throw new BizException(HttpStatus.BAD_REQUEST, "单次申请积分需为 1 到 100000 的整数");
        }
        return request.amount();
    }

    private String normalizedClientRequestId(String clientRequestId) {
        if (!StringUtils.hasText(clientRequestId)) {
            return null;
        }
        String trimmed = clientRequestId.trim();
        if (trimmed.length() > 80) {
            throw new BizException(HttpStatus.BAD_REQUEST, "客户端请求编号不能超过 80 个字符");
        }
        return trimmed;
    }

    private void requireDemoMode() {
        if (!appProperties.demoMode()) {
            throw new BizException(HttpStatus.SERVICE_UNAVAILABLE, "模拟积分功能仅在演示模式下开放");
        }
    }

    private long clampSize(long size, long defaultSize, long maxSize) {
        if (size <= 0L) {
            return defaultSize;
        }
        return Math.min(size, maxSize);
    }

    private long safeLong(Long value) {
        return value == null ? 0L : value;
    }
}
