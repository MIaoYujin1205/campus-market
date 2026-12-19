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
import com.campusmarket.domain.CreditScoreLog;
import com.campusmarket.domain.User;
import com.campusmarket.dto.ReviewDtos.CreditLogView;
import com.campusmarket.dto.ReviewDtos.CreditSummaryView;
import com.campusmarket.mapper.CreditScoreLogMapper;
import com.campusmarket.mapper.UserMapper;

/**
 * 信用分的最小实现：初始 100，上下限 0–150。
 *
 * 每次调整都先锁用户行，再写入一条不可变的信用流水；分数与流水必须同时成功或同时回滚。
 * 幂等键用于防止重复评分/重复审核造成二次调整。这里是演示规则，不是征信产品。
 */
@Service
public class CreditService {

    public static final int INITIAL_SCORE = 100;
    public static final int MIN_SCORE = 0;
    public static final int MAX_SCORE = 150;
    private static final int MAX_PAGE_SIZE = 100;

    private final UserMapper userMapper;
    private final CreditScoreLogMapper creditScoreLogMapper;

    public CreditService(UserMapper userMapper, CreditScoreLogMapper creditScoreLogMapper) {
        this.userMapper = userMapper;
        this.creditScoreLogMapper = creditScoreLogMapper;
    }

    @Transactional
    public CreditScoreLog adjust(Long userId, int delta, CreditReason reason, String referenceType,
                                 Long referenceId, String idempotencyKey, String note) {
        CreditScoreLog existing = creditScoreLogMapper.selectOne(Wrappers.<CreditScoreLog>lambdaQuery()
                .eq(CreditScoreLog::getIdempotencyKey, idempotencyKey));
        if (existing != null) {
            return existing;
        }
        User user = userId == null ? null : userMapper.selectByIdForUpdate(userId);
        if (user == null) {
            throw new BizException(HttpStatus.NOT_FOUND, "用户不存在");
        }
        int before = user.getCreditScore() == null ? INITIAL_SCORE : user.getCreditScore();
        int after = Math.max(MIN_SCORE, Math.min(MAX_SCORE, before + delta));
        int appliedDelta = after - before;
        LocalDateTime now = LocalDateTime.now();

        CreditScoreLog log = new CreditScoreLog();
        log.setUserId(userId);
        log.setDelta(appliedDelta);
        log.setScoreBefore(before);
        log.setScoreAfter(after);
        log.setReason(reason);
        log.setReferenceType(referenceType);
        log.setReferenceId(referenceId);
        log.setIdempotencyKey(idempotencyKey);
        log.setNote(note == null ? null : truncate(note, 300));
        log.setCreatedAt(now);
        creditScoreLogMapper.insert(log);

        if (appliedDelta != 0) {
            user.setCreditScore(after);
            user.setUpdatedAt(now);
            userMapper.updateById(user);
        }
        return log;
    }

    public CreditSummaryView getSummary(Long userId, long page, long size) {
        User user = userId == null ? null : userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(HttpStatus.NOT_FOUND, "用户不存在");
        }
        long safePage = Math.max(1, page);
        long safeSize = Math.min(Math.max(1, size), MAX_PAGE_SIZE);
        LambdaQueryWrapper<CreditScoreLog> wrapper = Wrappers.<CreditScoreLog>lambdaQuery()
                .eq(CreditScoreLog::getUserId, userId)
                .orderByDesc(CreditScoreLog::getCreatedAt)
                .orderByDesc(CreditScoreLog::getId);
        Page<CreditScoreLog> result = creditScoreLogMapper.selectPage(new Page<>(safePage, safeSize), wrapper);
        List<CreditLogView> items = result.getRecords().stream()
                .map(log -> new CreditLogView(log.getId(), log.getDelta(), log.getScoreBefore(),
                        log.getScoreAfter(), log.getReason(), log.getReferenceType(), log.getReferenceId(),
                        log.getNote(), log.getCreatedAt()))
                .toList();
        int current = user.getCreditScore() == null ? INITIAL_SCORE : user.getCreditScore();
        return new CreditSummaryView(userId, current, items, safePage, safeSize, result.getTotal());
    }

    private String truncate(String value, int maxLength) {
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
