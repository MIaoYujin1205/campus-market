package com.campusmarket.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
import com.campusmarket.domain.UserRole;
import com.campusmarket.dto.OrderDtos.CreateOrderRequest;
import com.campusmarket.dto.OrderDtos.OrderView;
import com.campusmarket.dto.OrderDtos.RefundRequest;
import com.campusmarket.dto.OrderDtos.RefundReviewRequest;
import com.campusmarket.security.UserPrincipal;
import com.campusmarket.service.OrderService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public ApiResponse<PageResult<OrderView>> list(@RequestParam(required = false) String role,
                                                   @RequestParam(required = false) OrderStatus status,
                                                   @RequestParam(defaultValue = "1") long page,
                                                   @RequestParam(defaultValue = "10") long size,
                                                   @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(orderService.listMine(principal.id(), role, status, page, size));
    }

    @GetMapping("/{id}")
    public ApiResponse<OrderView> detail(@PathVariable Long id,
                                         @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(orderService.getDetail(id, principal.id(), principal.role() == UserRole.ADMIN));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<OrderView>> create(@Valid @RequestBody CreateOrderRequest request,
                                                         @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(orderService.create(principal.id(), request)));
    }

    @PostMapping("/{id}/pay")
    public ApiResponse<OrderView> pay(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(orderService.pay(principal.id(), id));
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<OrderView> cancel(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(orderService.cancelUnpaid(principal.id(), id));
    }

    @PostMapping("/{id}/deliver")
    public ApiResponse<OrderView> deliver(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(orderService.deliver(principal.id(), id));
    }

    @PostMapping("/{id}/confirm")
    public ApiResponse<OrderView> confirm(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(orderService.confirm(principal.id(), id));
    }

    @PostMapping("/{id}/refund-request")
    public ApiResponse<OrderView> requestRefund(@PathVariable Long id,
                                                @Valid @RequestBody RefundRequest request,
                                                @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(orderService.requestRefund(principal.id(), id, request));
    }

    @PostMapping("/{id}/refund-review")
    public ApiResponse<OrderView> reviewRefund(@PathVariable Long id,
                                               @Valid @RequestBody RefundReviewRequest request,
                                               @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(orderService.reviewRefundBySeller(principal.id(), id, request));
    }
}
