package com.campusmarket.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusmarket.domain.Item;

public interface ItemMapper extends BaseMapper<Item> {

    /**
     * 状态流转与编辑前锁定商品行，避免管理员审核与卖家编辑互相覆盖。
     * H2 (MODE=MySQL) 与 MySQL 都支持 SELECT ... FOR UPDATE。
     */
    @Select("SELECT * FROM items WHERE id = #{id} FOR UPDATE")
    Item selectByIdForUpdate(@Param("id") Long id);
}
