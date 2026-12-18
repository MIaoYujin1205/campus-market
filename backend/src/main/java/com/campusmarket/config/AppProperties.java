package com.campusmarket.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * 项目级开关。demoMode=true 时：
 * 1) 校园认证验证码会直接返回给前端展示；
 * 2) 种子演示账号会在 seedDemoData=true 时创建。
 * 本项目只用于学习展示，不接入真实支付通道。
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        @DefaultValue("true") boolean demoMode,
        @DefaultValue("false") boolean seedDemoData
) {
}
