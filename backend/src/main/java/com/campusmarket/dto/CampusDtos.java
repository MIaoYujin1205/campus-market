package com.campusmarket.dto;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * 模拟校园认证相关对象。真实上线时学号归属需学校授权核验，本项目不连接学校系统。
 */
public final class CampusDtos {

    private CampusDtos() {
    }

    public record VerificationCodeRequest(
            @NotBlank(message = "学号不能为空")
            @Pattern(regexp = "^[A-Za-z0-9-]{4,30}$", message = "学号格式不正确")
            String studentId
    ) {
    }

    public record VerificationCodeResponse(
            Long verificationId,
            String maskedStudentId,
            String email,
            String demoCode,
            LocalDateTime expiresAt,
            int maxAttempts
    ) {
    }

    public record VerifyRequest(
            @NotNull(message = "验证请求不能为空")
            Long verificationId,

            @NotBlank(message = "验证码不能为空")
            @Pattern(regexp = "^[0-9]{6}$", message = "验证码为 6 位数字")
            String code
    ) {
    }
}
