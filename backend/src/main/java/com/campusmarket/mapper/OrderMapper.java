package com.campusmarket.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusmarket.domain.Order;

public interface OrderMapper extends BaseMapper<Order> {

    /**
     * 下单后的所有状态流转都先锁订单行，避免支付、退款与自动任务的并发竞争。
     */
    @Select("SELECT * FROM orders WHERE id = #{id} FOR UPDATE")
    Order selectByIdForUpdate(@Param("id") Long id);
}
