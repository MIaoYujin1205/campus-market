package com.campusmarket.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * 图片上传与商品图片数量限制。上传目录默认在本地，部署时建议挂载持久化卷；
 * 当前阶段不接入对象存储，避免引入额外依赖和费用。
 */
@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(
        @DefaultValue("./data/uploads") String uploadDir,
        @DefaultValue("5242880") long maxImageBytes,
        @DefaultValue("4096") int maxImageDimension,
        @DefaultValue("16000000") long maxImagePixels,
        @DefaultValue("5") int maxImagesPerItem,
        @DefaultValue("30") int maxUploadsPerHour
) {
}
