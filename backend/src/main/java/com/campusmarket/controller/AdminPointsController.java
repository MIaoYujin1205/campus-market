package com.campusmarket.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.common.PageResult;
import com.campusmarket.domain.PointsRequestStatus;
import com.campusmarket.dto.PointsDtos.PointsRequestView;
import com.campusmarket.dto.PointsDtos.ReviewRequest;
import com.campusmarket.security.UserPrincipal;
import com.campusmarket.service.AdminPointsService;

import jakarta.validation.Valid;

/**
 * 管理员审核模拟充值与模拟提现。所有接口仅管理员可用，且受 CSRF 保护。
 */
@RestController
@RequestMapping("/api/v1/admin/points")
@PreAuthorize("hasRole('ADMIN')")
public class AdminPointsController {

    private final AdminPointsService adminPointsService;

    public AdminPointsController(AdminPointsService adminPointsService) {
        this.adminPointsService = adminPointsService;
    }

    @GetMapping("/recharges")
    public ApiResponse<PageResult<PointsRequestView>> recharges(
            @RequestParam(required = false) PointsRequestStatus status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size
    ) {
        return ApiResponse.ok(adminPointsService.listRecharges(status, keyword, page, size));
    }

    @PostMapping("/recharges/{id}/review")
    public ApiResponse<PointsRequestView> reviewRecharge(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody ReviewRequest request
    ) {
        return ApiResponse.ok(adminPointsService.reviewRecharge(principal.id(), id, request));
    }

    @GetMapping("/withdrawals")
    public ApiResponse<PageResult<PointsRequestView>> withdrawals(
            @RequestParam(required = false) PointsRequestStatus status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size
    ) {
        return ApiResponse.ok(adminPointsService.listWithdrawals(status, keyword, page, size));
    }

    @PostMapping("/withdrawals/{id}/review")
    public ApiResponse<PointsRequestView> reviewWithdrawal(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody ReviewRequest request
    ) {
        return ApiResponse.ok(adminPointsService.reviewWithdrawal(principal.id(), id, request));
    }
}
