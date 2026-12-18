package com.campusmarket.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.common.PageResult;
import com.campusmarket.dto.PointsDtos.AmountRequest;
import com.campusmarket.dto.PointsDtos.PointsRequestView;
import com.campusmarket.dto.PointsDtos.PointsSummaryView;
import com.campusmarket.dto.PointsDtos.PointsTransactionView;
import com.campusmarket.security.UserPrincipal;
import com.campusmarket.service.PointsService;

import jakarta.validation.Valid;

/**
 * 模拟积分账户与模拟充提申请。所有接口都要求已登录；写接口需要 CSRF。
 */
@RestController
@RequestMapping("/api/v1/points")
public class PointsController {

    private final PointsService pointsService;

    public PointsController(PointsService pointsService) {
        this.pointsService = pointsService;
    }

    @GetMapping("/me")
    public ApiResponse<PointsSummaryView> me(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(pointsService.summary(principal.id()));
    }

    @GetMapping("/transactions")
    public ApiResponse<PageResult<PointsTransactionView>> transactions(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "12") long size
    ) {
        return ApiResponse.ok(pointsService.listTransactions(principal.id(), page, size));
    }

    @GetMapping("/recharges")
    public ApiResponse<PageResult<PointsRequestView>> recharges(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size
    ) {
        return ApiResponse.ok(pointsService.listRecharges(principal.id(), page, size));
    }

    @PostMapping("/recharges")
    public ResponseEntity<ApiResponse<PointsRequestView>> createRecharge(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody AmountRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(pointsService.createRecharge(principal.id(), request)));
    }

    @GetMapping("/withdrawals")
    public ApiResponse<PageResult<PointsRequestView>> withdrawals(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size
    ) {
        return ApiResponse.ok(pointsService.listWithdrawals(principal.id(), page, size));
    }

    @PostMapping("/withdrawals")
    public ResponseEntity<ApiResponse<PointsRequestView>> createWithdrawal(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody AmountRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(pointsService.createWithdrawal(principal.id(), request)));
    }
}
