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
import com.campusmarket.domain.ReportStatus;
import com.campusmarket.domain.ReportTargetType;
import com.campusmarket.dto.ReportDtos.ReportReviewRequest;
import com.campusmarket.dto.ReportDtos.ReportView;
import com.campusmarket.security.UserPrincipal;
import com.campusmarket.service.ReportService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/admin/reports")
@PreAuthorize("hasRole('ADMIN')")
public class AdminReportController {

    private final ReportService reportService;

    public AdminReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping
    public ApiResponse<PageResult<ReportView>> list(@RequestParam(required = false) ReportStatus status,
                                                    @RequestParam(required = false) ReportTargetType targetType,
                                                    @RequestParam(defaultValue = "1") long page,
                                                    @RequestParam(defaultValue = "20") long size) {
        return ApiResponse.ok(reportService.listAdmin(status, targetType, page, size));
    }

    @PostMapping("/{id}/review")
    public ApiResponse<ReportView> review(@PathVariable Long id,
                                          @Valid @RequestBody ReportReviewRequest request,
                                          @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(reportService.review(principal.id(), id, request));
    }
}
