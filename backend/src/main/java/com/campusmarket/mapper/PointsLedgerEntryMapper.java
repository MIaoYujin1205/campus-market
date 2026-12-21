package com.campusmarket.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusmarket.domain.PointsLedgerEntry;
import com.campusmarket.domain.PointsTransactionType;

public interface PointsLedgerEntryMapper extends BaseMapper<PointsLedgerEntry> {

    record AvailableEntry(PointsTransactionType txnType, Long referenceId, long amount, long balanceAfter) {}

    // 同一账户在行锁内写入分录。按分录主键回放，不能使用加锁前生成的交易时间排序。
    @Select("""
            SELECT t.txn_type, t.reference_id, e.amount, e.balance_after
            FROM points_ledger_entries e
            JOIN points_transactions t ON t.id = e.transaction_id
            JOIN points_accounts a ON a.id = e.account_id
            WHERE a.owner_type = 'USER'
              AND a.owner_id = #{userId}
              AND a.bucket = 'AVAILABLE'
            ORDER BY e.id
            """)
    List<AvailableEntry> selectAvailableHistory(@Param("userId") Long userId);
}
