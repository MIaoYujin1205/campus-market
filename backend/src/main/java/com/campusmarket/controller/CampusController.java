package com.campusmarket.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.dto.CampusDtos.VerificationCodeRequest;
import com.campusmarket.dto.CampusDtos.VerificationCodeResponse;
import com.campusmarket.dto.CampusDtos.VerifyRequest;
import com.campusmarket.dto.UserDtos.UserMe;
import com.campusmarket.security.UserPrincipal;
import com.campusmarket.service.CampusVerificationService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/campus")
public class CampusController {

    private final CampusVerificationService campusVerificationService;

    public CampusController(CampusVerificationService campusVerificationService) {
        this.campusVerificationService = campusVerificationService;
    }

    @PostMapping("/verification-codes")
    public ResponseEntity<ApiResponse<VerificationCodeResponse>> sendCode(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody VerificationCodeRequest request,
            HttpServletRequest httpRequest
    ) {
        VerificationCodeResponse response = campusVerificationService.sendCode(
                principal.id(),
                request.studentId(),
                httpRequest.getRemoteAddr()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @PostMapping("/verify")
    public ApiResponse<UserMe> verify(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody VerifyRequest request
    ) {
        return ApiResponse.ok(campusVerificationService.verify(principal.id(), request));
    }
}
