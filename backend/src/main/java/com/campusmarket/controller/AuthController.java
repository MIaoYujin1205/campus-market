package com.campusmarket.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.dto.AuthDtos.CsrfResponse;
import com.campusmarket.dto.AuthDtos.LoginRequest;
import com.campusmarket.dto.AuthDtos.RegisterRequest;
import com.campusmarket.dto.UserDtos.UserMe;
import com.campusmarket.security.UserPrincipal;
import com.campusmarket.service.AuthService;
import com.campusmarket.service.UserService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final UserService userService;
    private final SecurityContextRepository securityContextRepository;

    public AuthController(
            AuthService authService,
            UserService userService,
            SecurityContextRepository securityContextRepository
    ) {
        this.authService = authService;
        this.userService = userService;
        this.securityContextRepository = securityContextRepository;
    }

    /**
     * 前端在启动、登录、退出后调用，读取 XSRF-TOKEN Cookie 并放到 X-XSRF-TOKEN 请求头。
     */
    @GetMapping("/csrf")
    public ApiResponse<CsrfResponse> csrf(CsrfToken csrfToken) {
        return ApiResponse.ok(new CsrfResponse(
                "X-XSRF-TOKEN",
                "XSRF-TOKEN",
                csrfToken.getToken()
        ));
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<UserMe>> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(authService.register(request)));
    }

    /**
     * 登录成功后才把 SecurityContext 存入 Session；同时调用 changeSessionId 防会话固定攻击。
     */
    @PostMapping("/login")
    public ApiResponse<UserMe> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        AuthService.LoginResult result = authService.login(request);

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(result.authentication());
        SecurityContextHolder.setContext(context);

        HttpSession session = httpRequest.getSession(true);
        httpRequest.changeSessionId();
        securityContextRepository.saveContext(context, httpRequest, httpResponse);
        session.setMaxInactiveInterval(30 * 60);

        return ApiResponse.ok(result.user());
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(HttpServletRequest request) {
        SecurityContextHolder.clearContext();
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return ApiResponse.ok(null);
    }

    @GetMapping("/me")
    public ApiResponse<UserMe> me(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(userService.getMe(principal.id()));
    }
}
