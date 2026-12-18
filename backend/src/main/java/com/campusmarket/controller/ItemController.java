package com.campusmarket.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.common.PageResult;
import com.campusmarket.domain.UserRole;
import com.campusmarket.dto.ItemDtos.ItemDetail;
import com.campusmarket.dto.ItemDtos.ItemSummary;
import com.campusmarket.dto.ItemDtos.SaveItemRequest;
import com.campusmarket.security.UserPrincipal;
import com.campusmarket.service.ItemService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/items")
public class ItemController {

    private final ItemService itemService;

    public ItemController(ItemService itemService) {
        this.itemService = itemService;
    }

    @GetMapping
    public ApiResponse<PageResult<ItemSummary>> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Integer minPoints,
            @RequestParam(required = false) Integer maxPoints,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "12") long size
    ) {
        return ApiResponse.ok(itemService.search(keyword, categoryId, minPoints, maxPoints, sort, page, size));
    }

    /**
     * 字面路径 /mine 比 /{id} 更具体；认证由 SecurityConfig 单独保证。
     */
    @GetMapping("/mine")
    public ApiResponse<PageResult<ItemSummary>> myItems(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "12") long size
    ) {
        return ApiResponse.ok(itemService.listMine(principal.id(), page, size));
    }

    @GetMapping("/{id}")
    public ApiResponse<ItemDetail> detail(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        boolean admin = principal != null && principal.role() == UserRole.ADMIN;
        Long viewerId = principal == null ? null : principal.id();
        return ApiResponse.ok(itemService.getDetail(id, viewerId, admin));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ItemDetail>> create(
            @Valid @RequestBody SaveItemRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(itemService.create(principal.id(), request)));
    }

    @PutMapping("/{id}")
    public ApiResponse<ItemDetail> update(
            @PathVariable Long id,
            @Valid @RequestBody SaveItemRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok(itemService.update(principal.id(), id, request));
    }

    @PostMapping("/{id}/off-shelf")
    public ApiResponse<ItemDetail> offShelf(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok(itemService.offShelf(principal.id(), id));
    }

    @PostMapping("/{id}/submit")
    public ApiResponse<ItemDetail> submit(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok(itemService.submit(principal.id(), id));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        itemService.delete(principal.id(), id);
        return ApiResponse.ok(null);
    }
}
