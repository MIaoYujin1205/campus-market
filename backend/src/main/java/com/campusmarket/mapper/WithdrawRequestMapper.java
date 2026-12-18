package com.campusmarket.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusmarket.domain.WithdrawRequest;

public interface WithdrawRequestMapper extends BaseMapper<WithdrawRequest> {

    @Select("SELECT * FROM withdraw_requests WHERE id = #{id} FOR UPDATE")
    WithdrawRequest selectByIdForUpdate(@Param("id") Long id);
}
