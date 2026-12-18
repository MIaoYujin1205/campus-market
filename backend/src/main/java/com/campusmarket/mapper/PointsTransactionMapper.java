package com.campusmarket.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campusmarket.domain.PointsTransaction;

public interface PointsTransactionMapper extends BaseMapper<PointsTransaction> {

    /**
     * 用户只能看到自己任一积分账户参与过的交易；平台内部交易不会出现在用户流水中。
     */
    @Select("""
            SELECT t.* FROM points_transactions t
            WHERE EXISTS (
                SELECT 1
                FROM points_ledger_entries e
                JOIN points_accounts a ON a.id = e.account_id
                WHERE e.transaction_id = t.id
                  AND a.owner_type = 'USER'
                  AND a.owner_id = #{userId}
            )
            ORDER BY t.created_at DESC, t.id DESC
            """)
    IPage<PointsTransaction> selectUserTransactions(
            IPage<PointsTransaction> page,
            @Param("userId") Long userId
    );
}
