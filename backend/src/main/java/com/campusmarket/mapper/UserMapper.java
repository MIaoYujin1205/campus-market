package com.campusmarket.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusmarket.domain.User;

public interface UserMapper extends BaseMapper<User> {

    /**
     * 资料、封禁、校园认证与信用分写入共用用户行锁，必须在事务内调用。
     */
    @Select("SELECT * FROM users WHERE id = #{id} FOR UPDATE")
    User selectByIdForUpdate(@Param("id") Long id);
}
