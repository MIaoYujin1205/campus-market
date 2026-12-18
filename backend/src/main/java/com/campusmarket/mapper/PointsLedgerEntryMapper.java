package com.campusmarket.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusmarket.domain.PointsLedgerEntry;

public interface PointsLedgerEntryMapper extends BaseMapper<PointsLedgerEntry> {

    /**
     * 已结算的演示销售所得：只统计 ORDER_SETTLE / DEMO_SALE_SETTLE 对可用桶的正向入账。
     * 充值 RECHARGE 不在此列，因此充值积分不会进入可提现额度。
     */
    @Select("""
            SELECT COALESCE(SUM(e.amount), 0)
            FROM points_ledger_entries e
            JOIN points_transactions t ON t.id = e.transaction_id
            JOIN points_accounts a ON a.id = e.account_id
            WHERE a.owner_type = 'USER'
              AND a.owner_id = #{userId}
              AND a.bucket = 'AVAILABLE'
              AND t.txn_type IN ('ORDER_SETTLE', 'DEMO_SALE_SETTLE')
              AND e.amount > 0
            """)
    Long selectSettledIncome(@Param("userId") Long userId);
}
