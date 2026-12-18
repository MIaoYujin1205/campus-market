package com.campusmarket.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.dto.UserDtos.PublicUserProfile;
import com.campusmarket.dto.UserDtos.UpdateContactRequest;
import com.campusmarket.dto.UserDtos.UpdateProfileRequest;
import com.campusmarket.dto.UserDtos.UserMe;
import com.campusmarket.security.UserPrincipal;
import com.campusmarket.service.UserService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    /**
     * 公开主页：不返回邮箱、学号和联系方式。联系方式只在后续订单支付成功后授权可见。
     */
    @GetMapping("/{id}")
    public ApiResponse<PublicUserProfile> publicProfile(@PathVariable Long id) {
        return ApiResponse.ok(userService.publicProfile(id));
    }

    @PatchMapping("/me")
    public ApiResponse<UserMe> updateMe(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody UpdateProfileRequest request
    ) {
        return ApiResponse.ok(userService.updateProfile(principal.id(), request));
    }

    @PutMapping("/me/contact")
    public ApiResponse<UserMe> updateContact(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody UpdateContactRequest request
    ) {
        return ApiResponse.ok(userService.updateContact(principal.id(), request));
    }
}
