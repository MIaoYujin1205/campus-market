package com.campusmarket.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.campusmarket.mapper.PointsLedgerEntryMapper.AvailableEntry;

/** 按可用账户的记账顺序区分充值与销售所得，不修改历史分录。 */
record WithdrawalQuota(long settledIncome, long withdrawable, Map<Long, Long> frozenSales) {

    static WithdrawalQuota from(List<AvailableEntry> entries) {
        long income = 0;
        long sales = 0;
        long netWithdrawals = 0;
        Map<Long, Long> paidSales = new HashMap<>();
        Map<Long, Long> frozenSales = new HashMap<>();
        for (AvailableEntry entry : entries) {
            long amount = entry.amount();
            Long ref = entry.referenceId();
            switch (entry.txnType()) {
                case DEMO_SALE_SETTLE, ORDER_SETTLE -> {
                    income = Math.addExact(income, amount);
                    sales = Math.addExact(sales, amount);
                }
                case RECHARGE -> { /* 只增加可用余额 */ }
                case ORDER_PAY -> {
                    // 先用充值积分，只有支付后余额不足以覆盖原销售余额时才消耗销售所得。
                    long used = Math.max(0, sales - entry.balanceAfter());
                    paidSales.put(ref, used);
                    sales -= used;
                }
                case ORDER_REFUND -> sales = Math.addExact(sales, restore(paidSales, ref, amount));
                case WITHDRAW_FREEZE -> {
                    // 旧版可能误冻充值积分，解冻时只能恢复当时真正占用的销售所得。
                    long used = Math.min(sales, Math.negateExact(amount));
                    frozenSales.put(ref, used);
                    sales -= used;
                    netWithdrawals = Math.subtractExact(netWithdrawals, amount);
                }
                case WITHDRAW_UNFREEZE -> {
                    sales = Math.addExact(sales, restore(frozenSales, ref, amount));
                    netWithdrawals = Math.subtractExact(netWithdrawals, amount);
                }
                case DEMO_FUNDING, WITHDRAW_SETTLE ->
                        throw new IllegalStateException("可用账户出现不适用的积分交易");
            }
        }
        // 已通过的历史提现同样占用累计销售上限，不能通过后续退款重复获得额度。
        long limit = Math.max(0, income - netWithdrawals);
        return new WithdrawalQuota(income, Math.min(sales, limit), frozenSales);
    }

    private static long restore(Map<Long, Long> usedSales, Long id, long amount) {
        Long used = usedSales.remove(id);
        if (used == null || used > amount) {
            throw new IllegalStateException("积分退回与原始扣减不匹配");
        }
        return used;
    }

    boolean coversFreeze(long requestId, long amount) {
        return frozenSales.getOrDefault(requestId, 0L) == amount;
    }
}
