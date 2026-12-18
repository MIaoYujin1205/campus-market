package com.campusmarket.service;

import java.time.LocalDateTime;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campusmarket.common.BizException;
import com.campusmarket.config.SecurityProperties;
import com.campusmarket.domain.CampusStatus;
import com.campusmarket.domain.User;
import com.campusmarket.domain.UserRole;
import com.campusmarket.domain.UserStatus;
import com.campusmarket.dto.AuthDtos.LoginRequest;
import com.campusmarket.dto.AuthDtos.RegisterRequest;
import com.campusmarket.dto.UserDtos.UserMe;
import com.campusmarket.mapper.UserMapper;
import com.campusmarket.security.LoginAttemptService;
import com.campusmarket.security.UserPrincipal;

@Service
public class AuthService {

    /**
     * 登录成功后的结果：Authentication 用于写入 SecurityContext，
     * UserMe 用于返回给前端展示。
     */
    public record LoginResult(Authentication authentication, UserMe user) {
    }

    private final UserMapper userMapper;
    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final LoginAttemptService loginAttemptService;
    private final SecurityProperties securityProperties;
    private final PointsAccountService pointsAccountService;

    public AuthService(
            UserMapper userMapper,
            UserService userService,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            LoginAttemptService loginAttemptService,
            SecurityProperties securityProperties,
            PointsAccountService pointsAccountService
    ) {
        this.userMapper = userMapper;
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.loginAttemptService = loginAttemptService;
        this.securityProperties = securityProperties;
        this.pointsAccountService = pointsAccountService;
    }

    @Transactional
    public UserMe register(RegisterRequest request) {
        String email = userService.normalizeEmail(request.email());
        Long existing = userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getEmail, email));
        if (existing > 0) {
            throw new BizException(HttpStatus.CONFLICT, "该邮箱已注册");
        }

        LocalDateTime now = LocalDateTime.now();
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setNickname(request.nickname().trim());
        user.setRole(UserRole.USER);
        user.setStatus(UserStatus.ACTIVE);
        user.setCampusStatus(CampusStatus.UNVERIFIED);
        user.setCreditScore(100);
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        userMapper.insert(user);
        pointsAccountService.ensureUserAccounts(user.getId());
        return userService.toMe(user);
    }

    public LoginResult login(LoginRequest request) {
        String email = userService.normalizeEmail(request.email());
        if (loginAttemptService.isBlocked(email)) {
            throw new BizException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "登录失败次数过多，请 " + securityProperties.loginWindowMinutes() + " 分钟后再试"
            );
        }
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, request.password())
            );
            loginAttemptService.reset(email);
            UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
            User user = userService.requireById(principal.id());
            return new LoginResult(authentication, userService.toMe(user));
        } catch (AuthenticationException ex) {
            // 不区分“邮箱不存在 / 密码错误 / 账号被封禁”，避免账号枚举。
            loginAttemptService.recordFailure(email);
            throw new BizException(HttpStatus.UNAUTHORIZED, "邮箱或密码错误，或账号不可用");
        }
    }
}
