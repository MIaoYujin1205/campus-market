package com.campusmarket.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.dto.ReviewDtos.ReviewRequest;
import com.campusmarket.dto.ReviewDtos.ReviewView;
import com.campusmarket.dto.ReviewDtos.UserReviewPage;
import com.campusmarket.security.UserPrincipal;
import com.campusmarket.service.ReviewService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @PostMapping("/orders/{orderId}/review")
    public ApiResponse<ReviewView> submit(@PathVariable Long orderId,
                                          @Valid @RequestBody ReviewRequest request,
                                          @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(reviewService.submit(principal.id(), orderId, request));
    }

    @GetMapping("/users/{userId}/reviews")
    public ApiResponse<UserReviewPage> listForUser(@PathVariable Long userId,
                                                   @RequestParam(defaultValue = "1") long page,
                                                   @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(reviewService.listForUser(userId, page, size));
    }
}
