package com.campusmarket.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusmarket.domain.Report;

public interface ReportMapper extends BaseMapper<Report> {

    @Select("SELECT * FROM reports WHERE id = #{id} FOR UPDATE")
    Report selectByIdForUpdate(@Param("id") Long id);
}
