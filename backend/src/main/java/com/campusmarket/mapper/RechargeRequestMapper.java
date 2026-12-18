package com.campusmarket.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusmarket.domain.RechargeRequest;

public interface RechargeRequestMapper extends BaseMapper<RechargeRequest> {

    @Select("SELECT * FROM recharge_requests WHERE id = #{id} FOR UPDATE")
    RechargeRequest selectByIdForUpdate(@Param("id") Long id);
}
