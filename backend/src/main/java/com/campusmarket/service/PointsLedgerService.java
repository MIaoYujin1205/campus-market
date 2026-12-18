package com.campusmarket.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campusmarket.common.BizException;
import com.campusmarket.domain.PointsAccount;
import com.campusmarket.domain.PointsBucket;
import com.campusmarket.domain.PointsLedgerEntry;
import com.campusmarket.domain.PointsOwnerType;
import com.campusmarket.domain.PointsTransaction;
import com.campusmarket.domain.PointsTransactionType;
import com.campusmarket.mapper.PointsAccountMapper;
import com.campusmarket.mapper.PointsLedgerEntryMapper;
import com.campusmarket.mapper.PointsTransactionMapper;

/**
 * 所有积分变化的唯一入口：一笔交易至少两条分录，借贷金额之和为 0。
 * 不在这里直接改余额，是先写交易/分录并锁定账户后统一更新账户。
 */
@Service
public class PointsLedgerService {

    public record Posting(PointsOwnerType ownerType, long ownerId, PointsBucket bucket, long amount) {
    }

    private record ResolvedPosting(Posting posting, Long accountId) {
    }

    private record LockedPosting(Posting posting, PointsAccount account, long newBalance) {
    }

    private final PointsAccountMapper accountMapper;
    private final PointsTransactionMapper transactionMapper;
    private final PointsLedgerEntryMapper entryMapper;
    private final PointsAccountService accountService;

    public PointsLedgerService(
            PointsAccountMapper accountMapper,
            PointsTransactionMapper transactionMapper,
            PointsLedgerEntryMapper entryMapper,
            PointsAccountService accountService
    ) {
        this.accountMapper = accountMapper;
        this.transactionMapper = transactionMapper;
        this.entryMapper = entryMapper;
        this.accountService = accountService;
    }

    /**
     * 记一笔积分交易。idempotencyKey 是业务幂等键；同一键重复调用只返回已有交易。
     */
    @Transactional
    public PointsTransaction post(
            String idempotencyKey,
            PointsTransactionType type,
            long amount,
            String referenceType,
            Long referenceId,
            String memo,
            List<Posting> postings
    ) {
        if (!StringUtils.hasText(idempotencyKey) || type == null || amount <= 0
                || postings == null || postings.isEmpty()) {
            throw new IllegalArgumentException("积分交易参数不完整");
        }

        PointsTransaction existing = transactionMapper.selectOne(new LambdaQueryWrapper<PointsTransaction>()
                .eq(PointsTransaction::getIdempotencyKey, idempotencyKey));
        if (existing != null) {
            if (existing.getTxnType() != type
                    || existing.getAmount() != amount
                    || !Objects.equals(existing.getReferenceType(), referenceType)
                    || !Objects.equals(existing.getReferenceId(), referenceId)) {
                throw new BizException(HttpStatus.CONFLICT, "幂等键已被其他积分交易使用");
            }
            return existing;
        }

        long sum = 0L;
        Set<String> seen = new HashSet<>();
        for (Posting posting : postings) {
            validatePosting(posting);
            String key = posting.ownerType() + ":" + posting.ownerId() + ":" + posting.bucket();
            if (!seen.add(key)) {
                throw new IllegalArgumentException("同一笔积分交易不能包含重复账户分录");
            }
            sum = Math.addExact(sum, posting.amount());
        }
        if (sum != 0L) {
            throw new IllegalArgumentException("积分交易借方与贷方必须平衡");
        }

        List<ResolvedPosting> resolved = new ArrayList<>();
        for (Posting posting : postings) {
            if (posting.ownerType() == PointsOwnerType.USER) {
                accountService.ensureUserAccounts(posting.ownerId());
            }
            PointsAccount account = accountService.requireAccount(
                    posting.ownerType(), posting.ownerId(), posting.bucket());
            resolved.add(new ResolvedPosting(posting, account.getId()));
        }
        // 固定按账户 id 升序加锁，避免两个并发交易互相等待形成死锁。
        resolved.sort(Comparator.comparing(ResolvedPosting::accountId));

        LocalDateTime now = LocalDateTime.now();
        List<LockedPosting> lockedPostings = new ArrayList<>();
        for (ResolvedPosting item : resolved) {
            PointsAccount locked = accountMapper.selectByIdForUpdate(item.accountId());
            if (locked == null) {
                throw new BizException(HttpStatus.INTERNAL_SERVER_ERROR, "积分账户初始化异常");
            }
            long newBalance = Math.addExact(locked.getBalance(), item.posting().amount());
            if (item.posting().bucket() != PointsBucket.ISSUE && newBalance < 0L) {
                throw new BizException(HttpStatus.CONFLICT, "积分账户余额不足");
            }
            lockedPostings.add(new LockedPosting(item.posting(), locked, newBalance));
        }

        PointsTransaction transaction = new PointsTransaction();
        transaction.setTxnNo("PT" + UUID.randomUUID().toString().replace("-", "").toUpperCase(Locale.ROOT));
        transaction.setIdempotencyKey(idempotencyKey);
        transaction.setTxnType(type);
        transaction.setAmount(amount);
        transaction.setReferenceType(referenceType);
        transaction.setReferenceId(referenceId);
        transaction.setMemo(StringUtils.hasText(memo) ? memo : type.name());
        transaction.setCreatedAt(now);
        transactionMapper.insert(transaction);

        for (LockedPosting item : lockedPostings) {
            PointsAccount account = item.account();
            account.setBalance(item.newBalance());
            account.setUpdatedAt(now);
            accountMapper.updateById(account);

            PointsLedgerEntry entry = new PointsLedgerEntry();
            entry.setTransactionId(transaction.getId());
            entry.setAccountId(account.getId());
            entry.setAmount(item.posting().amount());
            entry.setBalanceAfter(item.newBalance());
            entry.setCreatedAt(now);
            entryMapper.insert(entry);
        }
        return transaction;
    }

    private void validatePosting(Posting posting) {
        if (posting == null || posting.ownerType() == null || posting.bucket() == null || posting.amount() == 0L) {
            throw new IllegalArgumentException("积分分录参数不完整");
        }
        boolean user = posting.ownerType() == PointsOwnerType.USER;
        if (user) {
            if (posting.ownerId() <= 0L
                    || (posting.bucket() != PointsBucket.AVAILABLE && posting.bucket() != PointsBucket.FROZEN)) {
                throw new IllegalArgumentException("用户积分分录的账户类型不合法");
            }
            return;
        }
        if (posting.ownerId() != 0L
                || (posting.bucket() != PointsBucket.ESCROW && posting.bucket() != PointsBucket.ISSUE)) {
            throw new IllegalArgumentException("平台积分分录的账户类型不合法");
        }
    }
}
