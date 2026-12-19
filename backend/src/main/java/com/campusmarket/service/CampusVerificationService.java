package com.campusmarket.service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campusmarket.common.BizException;
import com.campusmarket.config.AppProperties;
import com.campusmarket.config.SecurityProperties;
import com.campusmarket.domain.CampusStatus;
import com.campusmarket.domain.CampusVerificationRequest;
import com.campusmarket.domain.User;
import com.campusmarket.domain.VerificationStatus;
import com.campusmarket.dto.CampusDtos.VerificationCodeResponse;
import com.campusmarket.dto.CampusDtos.VerifyRequest;
import com.campusmarket.dto.UserDtos.UserMe;
import com.campusmarket.mapper.CampusVerificationRequestMapper;
import com.campusmarket.mapper.UserMapper;
import com.campusmarket.security.HashingService;

/**
 * 模拟校园认证：学号 + “邮箱验证码”。
 * 本项目不发送真实邮件、也不连接学校系统；验证码只在 demoMode 下返回，方便演示。
 * 真实上线需要学校授权、真实邮箱/学号核验、隐私合规和人工申诉流程。
 */
@Service
public class CampusVerificationService {

    private final CampusVerificationRequestMapper verificationMapper;
    private final UserMapper userMapper;
    private final UserService userService;
    private final HashingService hashingService;
    private final SecurityProperties securityProperties;
    private final AppProperties appProperties;
    private final SecureRandom secureRandom = new SecureRandom();

    public CampusVerificationService(
            CampusVerificationRequestMapper verificationMapper,
            UserMapper userMapper,
            UserService userService,
            HashingService hashingService,
            SecurityProperties securityProperties,
            AppProperties appProperties
    ) {
        this.verificationMapper = verificationMapper;
        this.userMapper = userMapper;
        this.userService = userService;
        this.hashingService = hashingService;
        this.securityProperties = securityProperties;
        this.appProperties = appProperties;
    }

    @Transactional
    public VerificationCodeResponse sendCode(Long userId, String rawStudentId, String requestIp) {
        User user = userService.requireActiveForUpdate(userId);
        if (user.getCampusStatus() == CampusStatus.VERIFIED) {
            throw new BizException(HttpStatus.CONFLICT, "已完成校园认证");
        }
        if (!appProperties.demoMode()) {
            throw new BizException(HttpStatus.SERVICE_UNAVAILABLE, "当前未接入真实邮件服务，仅支持演示模式");
        }

        LocalDateTime now = LocalDateTime.now();
        String normalizedStudentId = hashingService.normalizeStudentId(rawStudentId);
        String studentIdHash = hashingService.hashStudentId(normalizedStudentId);

        Long ownerCount = userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getStudentIdHash, studentIdHash)
                .ne(User::getId, userId));
        if (ownerCount > 0) {
            throw new BizException(HttpStatus.CONFLICT, "该学号已被其他账号认证");
        }

        String ip = requestIp == null || requestIp.isBlank() ? "unknown" : requestIp;
        Long ipCount = verificationMapper.selectCount(new LambdaQueryWrapper<CampusVerificationRequest>()
                .eq(CampusVerificationRequest::getRequestIp, ip)
                .ge(CampusVerificationRequest::getCreatedAt, now.minusHours(1)));
        if (ipCount >= securityProperties.verificationIpLimitPerHour()) {
            throw new BizException(HttpStatus.TOO_MANY_REQUESTS, "验证码请求过于频繁，请稍后再试");
        }

        CampusVerificationRequest latest = verificationMapper.selectOne(
                new LambdaQueryWrapper<CampusVerificationRequest>()
                        .eq(CampusVerificationRequest::getUserId, userId)
                        .orderByDesc(CampusVerificationRequest::getCreatedAt)
                        .orderByDesc(CampusVerificationRequest::getId)
                        .last("LIMIT 1")
        );
        if (latest != null) {
            LocalDateTime nextAllowed = latest.getCreatedAt().plusSeconds(securityProperties.verificationResendSeconds());
            if (nextAllowed.isAfter(now)) {
                long waitSeconds = Math.max(1, Duration.between(now, nextAllowed).toSeconds());
                throw new BizException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "验证码发送过于频繁，请 " + waitSeconds + " 秒后再试"
                );
            }
        }

        // 同一用户只保留最新的一条待验证请求。
        verificationMapper.update(null, new LambdaUpdateWrapper<CampusVerificationRequest>()
                .eq(CampusVerificationRequest::getUserId, userId)
                .eq(CampusVerificationRequest::getStatus, VerificationStatus.PENDING)
                .set(CampusVerificationRequest::getStatus, VerificationStatus.FAILED));

        String code = String.format("%06d", secureRandom.nextInt(1_000_000));
        int maxAttempts = securityProperties.verificationMaxAttempts();
        LocalDateTime expiresAt = now.plusMinutes(securityProperties.verificationCodeTtlMinutes());

        CampusVerificationRequest request = new CampusVerificationRequest();
        request.setUserId(userId);
        request.setEmail(user.getEmail());
        request.setStudentIdHash(studentIdHash);
        request.setStudentIdMasked(hashingService.maskStudentId(normalizedStudentId));
        request.setCodeHash(hashingService.hashVerificationCode(userId, studentIdHash, code));
        request.setStatus(VerificationStatus.PENDING);
        request.setAttempts(0);
        request.setMaxAttempts(maxAttempts);
        request.setExpiresAt(expiresAt);
        request.setRequestIp(ip);
        request.setCreatedAt(now);
        verificationMapper.insert(request);

        return new VerificationCodeResponse(
                request.getId(),
                request.getStudentIdMasked(),
                user.getEmail(),
                code,
                expiresAt,
                maxAttempts
        );
    }

    /**
     * noRollbackFor：验证码输错时也要把 attempts 和 FAILED 状态写回数据库，
     * 否则抛异常会让事务回滚，失败次数限制就失效了。
     */
    @Transactional(noRollbackFor = BizException.class)
    public UserMe verify(Long userId, VerifyRequest request) {
        User user = userService.requireActiveForUpdate(userId);
        CampusVerificationRequest pending = verificationMapper.selectById(request.verificationId());
        if (pending == null || !pending.getUserId().equals(userId)) {
            throw new BizException(HttpStatus.NOT_FOUND, "验证请求不存在");
        }
        if (pending.getStatus() == VerificationStatus.VERIFIED) {
            throw new BizException(HttpStatus.CONFLICT, "该验证请求已使用");
        }
        if (pending.getStatus() != VerificationStatus.PENDING) {
            throw new BizException(HttpStatus.BAD_REQUEST, "验证码已失效，请重新获取");
        }

        LocalDateTime now = LocalDateTime.now();
        if (!pending.getExpiresAt().isAfter(now)) {
            pending.setStatus(VerificationStatus.FAILED);
            verificationMapper.updateById(pending);
            throw new BizException(HttpStatus.BAD_REQUEST, "验证码已过期，请重新获取");
        }

        int attempts = pending.getAttempts() == null ? 0 : pending.getAttempts();
        int maxAttempts = pending.getMaxAttempts() == null
                ? securityProperties.verificationMaxAttempts()
                : pending.getMaxAttempts();
        if (attempts >= maxAttempts) {
            pending.setStatus(VerificationStatus.FAILED);
            verificationMapper.updateById(pending);
            throw new BizException(HttpStatus.BAD_REQUEST, "验证码尝试次数过多，请重新获取");
        }

        String actualHash = hashingService.hashVerificationCode(
                userId,
                pending.getStudentIdHash(),
                request.code()
        );
        if (!hashingService.matches(pending.getCodeHash(), actualHash)) {
            attempts++;
            pending.setAttempts(attempts);
            if (attempts >= maxAttempts) {
                pending.setStatus(VerificationStatus.FAILED);
            }
            verificationMapper.updateById(pending);
            if (attempts >= maxAttempts) {
                throw new BizException(HttpStatus.BAD_REQUEST, "验证码尝试次数过多，请重新获取");
            }
            throw new BizException(
                    HttpStatus.BAD_REQUEST,
                    "验证码错误，还可尝试 " + (maxAttempts - attempts) + " 次"
            );
        }

        if (user.getCampusStatus() == CampusStatus.VERIFIED) {
            throw new BizException(HttpStatus.CONFLICT, "已完成校园认证");
        }

        Long ownerCount = userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getStudentIdHash, pending.getStudentIdHash())
                .ne(User::getId, userId));
        if (ownerCount > 0) {
            pending.setStatus(VerificationStatus.FAILED);
            verificationMapper.updateById(pending);
            throw new BizException(HttpStatus.CONFLICT, "该学号已被其他账号认证");
        }

        pending.setStatus(VerificationStatus.VERIFIED);
        pending.setUsedAt(now);
        verificationMapper.updateById(pending);

        user.setCampusStatus(CampusStatus.VERIFIED);
        user.setStudentIdHash(pending.getStudentIdHash());
        user.setStudentIdMasked(pending.getStudentIdMasked());
        user.setUpdatedAt(now);
        userMapper.updateById(user);

        return userService.toMe(user);
    }
}
