package com.campusmarket.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusmarket.domain.PointsAccount;

public interface PointsAccountMapper extends BaseMapper<PointsAccount> {

    @Select("SELECT * FROM points_accounts WHERE id = #{id} FOR UPDATE")
    PointsAccount selectByIdForUpdate(@Param("id") Long id);
}
