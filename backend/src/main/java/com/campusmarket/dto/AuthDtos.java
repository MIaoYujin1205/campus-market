package com.campusmarket.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 认证模块的请求/响应对象。
 */
public final class AuthDtos {

    private AuthDtos() {
    }

    public record CsrfResponse(String headerName, String cookieName, String token) {
    }

    public record RegisterRequest(
            @NotBlank(message = "邮箱不能为空")
            @Email(message = "邮箱格式不正确")
            @Size(max = 120, message = "邮箱过长")
            String email,

            @NotBlank(message = "密码不能为空")
            @Pattern(
                    regexp = "^(?=.*[A-Za-z])(?=.*\\d)[\\x21-\\x7E]{8,64}$",
                    message = "密码需为 8-64 位，同时包含字母和数字，仅允许英文半角字符"
            )
            String password,

            @NotBlank(message = "昵称不能为空")
            @Size(min = 2, max = 20, message = "昵称长度需为 2-20 个字符")
            String nickname
    ) {
    }

    public record LoginRequest(
            @NotBlank(message = "邮箱不能为空")
            @Email(message = "邮箱格式不正确")
            String email,

            @NotBlank(message = "密码不能为空")
            String password
    ) {
    }
}
