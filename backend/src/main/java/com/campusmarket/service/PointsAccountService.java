package com.campusmarket.service;

import java.time.LocalDateTime;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campusmarket.common.BizException;
import com.campusmarket.domain.PointsAccount;
import com.campusmarket.domain.PointsBucket;
import com.campusmarket.domain.PointsOwnerType;
import com.campusmarket.mapper.PointsAccountMapper;

/**
 * 积分账户只创建和查询，不直接改余额；余额变化统一经过 PointsLedgerService 的双分录。
 */
@Service
public class PointsAccountService {

    private final PointsAccountMapper accountMapper;

    public PointsAccountService(PointsAccountMapper accountMapper) {
        this.accountMapper = accountMapper;
    }

    /**
     * 幂等地为用户准备可用和冻结两个账户。注册和启动种子都会调用。
     */
    @Transactional
    public void ensureUserAccounts(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("userId 不能为空");
        }
        ensureAccount(PointsOwnerType.USER, userId, PointsBucket.AVAILABLE);
        ensureAccount(PointsOwnerType.USER, userId, PointsBucket.FROZEN);
    }

    private void ensureAccount(PointsOwnerType ownerType, long ownerId, PointsBucket bucket) {
        Long count = accountMapper.selectCount(new LambdaQueryWrapper<PointsAccount>()
                .eq(PointsAccount::getOwnerType, ownerType)
                .eq(PointsAccount::getOwnerId, ownerId)
                .eq(PointsAccount::getBucket, bucket));
        if (count != null && count > 0) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        PointsAccount account = new PointsAccount();
        account.setOwnerType(ownerType);
        account.setOwnerId(ownerId);
        account.setBucket(bucket);
        account.setBalance(0L);
        account.setCreatedAt(now);
        account.setUpdatedAt(now);
        accountMapper.insert(account);
    }

    public PointsAccount requireAccount(PointsOwnerType ownerType, long ownerId, PointsBucket bucket) {
        PointsAccount account = accountMapper.selectOne(new LambdaQueryWrapper<PointsAccount>()
                .eq(PointsAccount::getOwnerType, ownerType)
                .eq(PointsAccount::getOwnerId, ownerId)
                .eq(PointsAccount::getBucket, bucket));
        if (account == null) {
            throw new BizException(HttpStatus.INTERNAL_SERVER_ERROR, "积分账户初始化异常");
        }
        return account;
    }

    /**
     * 锁定账户行，必须处于调用方的事务中。调用方应保证锁账户的顺序稳定。
     */
    public PointsAccount lockAccount(PointsOwnerType ownerType, long ownerId, PointsBucket bucket) {
        PointsAccount account = requireAccount(ownerType, ownerId, bucket);
        return accountMapper.selectByIdForUpdate(account.getId());
    }
}
