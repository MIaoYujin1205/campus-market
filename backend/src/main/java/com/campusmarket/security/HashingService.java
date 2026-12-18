package com.campusmarket.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Service;

import com.campusmarket.config.SecurityProperties;

/**
 * 学号、验证码的 HMAC-SHA256 哈希。
 * 数据库只保存不可逆哈希和脱敏后的学号；实际使用时 pepper 必须来自环境变量。
 */
@Service
public class HashingService {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final HexFormat HEX = HexFormat.of();

    private final SecurityProperties securityProperties;

    public HashingService(SecurityProperties securityProperties) {
        this.securityProperties = securityProperties;
    }

    public String normalizeStudentId(String raw) {
        return raw.trim().toUpperCase(Locale.ROOT).replace("-", "").replace(" ", "");
    }

    public String maskStudentId(String normalizedStudentId) {
        int length = normalizedStudentId.length();
        if (length <= 4) {
            return "*".repeat(length);
        }
        return normalizedStudentId.substring(0, 2)
                + "*".repeat(length - 4)
                + normalizedStudentId.substring(length - 2);
    }

    public String hashStudentId(String normalizedStudentId) {
        return hmac(securityProperties.studentIdPepper(), "student-id:" + normalizedStudentId);
    }

    public String hashVerificationCode(Long userId, String studentIdHash, String code) {
        return hmac(
                securityProperties.verificationCodePepper(),
                "verification-code:" + userId + ":" + studentIdHash + ":" + code
        );
    }

    public boolean matches(String expectedHash, String actualHash) {
        return MessageDigest.isEqual(
                expectedHash.getBytes(StandardCharsets.UTF_8),
                actualHash.getBytes(StandardCharsets.UTF_8)
        );
    }

    private String hmac(String pepper, String text) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(pepper.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
            return HEX.formatHex(mac.doFinal(text.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("无法计算 HMAC 哈希", ex);
        }
    }
}
