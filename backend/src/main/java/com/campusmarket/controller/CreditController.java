package com.campusmarket.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.dto.ReviewDtos.CreditSummaryView;
import com.campusmarket.security.UserPrincipal;
import com.campusmarket.service.CreditService;

@RestController
@RequestMapping("/api/v1/users/me/credit")
public class CreditController {

    private final CreditService creditService;

    public CreditController(CreditService creditService) {
        this.creditService = creditService;
    }

    @GetMapping
    public ApiResponse<CreditSummaryView> summary(@RequestParam(defaultValue = "1") long page,
                                                  @RequestParam(defaultValue = "20") long size,
                                                  @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(creditService.getSummary(principal.id(), page, size));
    }
}
