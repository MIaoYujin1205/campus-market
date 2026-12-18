package com.campusmarket.dto;

import java.time.LocalDateTime;

import com.campusmarket.domain.CampusStatus;
import com.campusmarket.domain.UserRole;
import com.campusmarket.domain.UserStatus;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 用户资料相关请求/响应对象。
 * 注意：联系方式只出现在 UserMe（本人可见）中，不出现在公开资料中。
 */
public final class UserDtos {

    private UserDtos() {
    }

    public record UserMe(
            Long id,
            String email,
            String nickname,
            UserRole role,
            UserStatus status,
            CampusStatus campusStatus,
            String studentIdMasked,
            String school,
            String major,
            String grade,
            String bio,
            Integer creditScore,
            String contactWechat,
            String contactQq,
            String contactPhone,
            LocalDateTime createdAt
    ) {
    }

    public record PublicUserProfile(
            Long id,
            String nickname,
            CampusStatus campusStatus,
            String school,
            String major,
            String grade,
            String bio,
            Integer creditScore,
            LocalDateTime createdAt
    ) {
    }

    public record AdminUserView(
            Long id,
            String email,
            String nickname,
            UserRole role,
            UserStatus status,
            CampusStatus campusStatus,
            String studentIdMasked,
            String school,
            Integer creditScore,
            LocalDateTime createdAt
    ) {
    }

    public record UpdateProfileRequest(
            @NotBlank(message = "昵称不能为空")
            @Size(min = 2, max = 20, message = "昵称长度需为 2-20 个字符")
            String nickname,

            @Size(max = 80, message = "学校名称不能超过 80 个字符")
            String school,

            @Size(max = 80, message = "专业名称不能超过 80 个字符")
            String major,

            @Size(max = 20, message = "年级不能超过 20 个字符")
            String grade,

            @Size(max = 200, message = "个人简介不能超过 200 个字符")
            String bio
    ) {
    }

    public record UpdateContactRequest(
            @Size(max = 50, message = "微信号不能超过 50 个字符")
            String wechat,

            @Size(max = 20, message = "QQ 号不能超过 20 个字符")
            String qq,

            @Size(max = 20, message = "手机号不能超过 20 个字符")
            String phone
    ) {
    }

    public record UpdateUserStatusRequest(
            @NotNull(message = "账号状态不能为空")
            UserStatus status
    ) {
    }
}
