package com.campusmarket.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * 安全相关参数。pepper 在生产环境必须通过环境变量替换为随机长字符串，
 * 且不能提交到 Git。默认值仅用于本地演示。
 */
@ConfigurationProperties(prefix = "app.security")
public record SecurityProperties(
        @DefaultValue("dev-only-student-id-pepper-change-me") String studentIdPepper,
        @DefaultValue("dev-only-verification-code-pepper-change-me") String verificationCodePepper,
        @DefaultValue("5") int loginMaxFailures,
        @DefaultValue("15") int loginWindowMinutes,
        @DefaultValue("10") int verificationCodeTtlMinutes,
        @DefaultValue("5") int verificationMaxAttempts,
        @DefaultValue("60") long verificationResendSeconds,
        @DefaultValue("30") int verificationIpLimitPerHour,
        @DefaultValue("false") boolean cookieSecure
) {
}
