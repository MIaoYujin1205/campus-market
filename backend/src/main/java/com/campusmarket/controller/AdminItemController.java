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
import com.campusmarket.domain.ItemStatus;
import com.campusmarket.dto.ItemDtos.ItemDetail;
import com.campusmarket.dto.ItemDtos.ItemSummary;
import com.campusmarket.dto.ItemDtos.ReviewItemRequest;
import com.campusmarket.security.UserPrincipal;
import com.campusmarket.service.ItemService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/admin/items")
@PreAuthorize("hasRole('ADMIN')")
public class AdminItemController {

    private final ItemService itemService;

    public AdminItemController(ItemService itemService) {
        this.itemService = itemService;
    }

    @GetMapping
    public ApiResponse<PageResult<ItemSummary>> list(
            @RequestParam(required = false) ItemStatus status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size
    ) {
        return ApiResponse.ok(itemService.adminList(status, keyword, page, size));
    }

    @PostMapping("/{id}/review")
    public ApiResponse<ItemDetail> review(
            @PathVariable Long id,
            @Valid @RequestBody ReviewItemRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok(itemService.review(principal.id(), id, request));
    }
}
