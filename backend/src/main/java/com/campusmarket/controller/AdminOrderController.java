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
import com.campusmarket.domain.OrderStatus;
import com.campusmarket.dto.OrderDtos.OrderView;
import com.campusmarket.dto.OrderDtos.RefundReviewRequest;
import com.campusmarket.security.UserPrincipal;
import com.campusmarket.service.OrderService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/admin/orders")
@PreAuthorize("hasRole('ADMIN')")
public class AdminOrderController {

    private final OrderService orderService;

    public AdminOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public ApiResponse<PageResult<OrderView>> list(@RequestParam(required = false) OrderStatus status,
                                                   @RequestParam(required = false) String keyword,
                                                   @RequestParam(defaultValue = "1") long page,
                                                   @RequestParam(defaultValue = "20") long size,
                                                   @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(orderService.listAdmin(principal.id(), status, keyword, page, size));
    }

    @PostMapping("/{id}/refund-review")
    public ApiResponse<OrderView> reviewRefund(@PathVariable Long id,
                                               @Valid @RequestBody RefundReviewRequest request,
                                               @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(orderService.reviewRefundByAdmin(principal.id(), id, request));
    }
}
