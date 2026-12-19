package com.campusmarket.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusmarket.domain.User;

public interface UserMapper extends BaseMapper<User> {

    /**
     * 信用分调整需要读取当前分数后再写回，因此先锁住用户行，避免并发评价/举报处理互相覆盖。
     */
    @Select("SELECT * FROM users WHERE id = #{id} FOR UPDATE")
    User selectByIdForUpdate(@Param("id") Long id);
}
