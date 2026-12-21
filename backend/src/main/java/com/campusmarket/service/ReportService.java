package com.campusmarket.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusmarket.common.BizException;
import com.campusmarket.common.PageResult;
import com.campusmarket.domain.AdminAuditLog;
import com.campusmarket.domain.CreditReason;
import com.campusmarket.domain.Item;
import com.campusmarket.domain.ItemStatus;
import com.campusmarket.domain.NotificationType;
import com.campusmarket.domain.Report;
import com.campusmarket.domain.ReportDecision;
import com.campusmarket.domain.ReportStatus;
import com.campusmarket.domain.ReportTargetType;
import com.campusmarket.domain.User;
import com.campusmarket.domain.UserStatus;
import com.campusmarket.dto.ReportDtos.CreateReportRequest;
import com.campusmarket.dto.ReportDtos.ReportReviewRequest;
import com.campusmarket.dto.ReportDtos.ReportView;
import com.campusmarket.mapper.AdminAuditLogMapper;
import com.campusmarket.mapper.ItemMapper;
import com.campusmarket.mapper.ReportMapper;
import com.campusmarket.mapper.UserMapper;

/**
 * 举报：用户只能举报商品或用户；管理员逐条人工判断。
 *
 * 防滥用规则：不能举报自己/自己的商品、同一目标同时只能有一条待处理举报、每用户每天最多 5 条。
 * 举报成立只按演示规则扣被举报方 5 分信用分并留审计/通知，不自动封号或下架。
 */
@Service
public class ReportService {

    private static final int DAILY_LIMIT = 5;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int UPHELD_CREDIT_PENALTY = -5;

    private final ReportMapper reportMapper;
    private final UserMapper userMapper;
    private final ItemMapper itemMapper;
    private final CreditService creditService;
    private final NotificationService notificationService;
    private final AdminAuditLogMapper adminAuditLogMapper;

    public ReportService(ReportMapper reportMapper, UserMapper userMapper, ItemMapper itemMapper,
                         CreditService creditService, NotificationService notificationService,
                         AdminAuditLogMapper adminAuditLogMapper) {
        this.reportMapper = reportMapper;
        this.userMapper = userMapper;
        this.itemMapper = itemMapper;
        this.creditService = creditService;
        this.notificationService = notificationService;
        this.adminAuditLogMapper = adminAuditLogMapper;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReportView create(Long reporterId, CreateReportRequest request) {
        if (request == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "请填写举报信息");
        }
        if (request.targetType() == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "请选择举报对象类型");
        }
        if (request.targetId() == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "请选择举报对象");
        }
        if (request.reason() == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "请选择举报原因");
        }
        String description = request.description() == null ? "" : request.description().trim();
        if (description.isEmpty()) {
            throw new BizException(HttpStatus.BAD_REQUEST, "请填写举报说明");
        }
        if (description.length() < 5 || description.length() > 500) {
            throw new BizException(HttpStatus.BAD_REQUEST, "举报说明需为 5 到 500 个字符");
        }

        Long targetOwnerId = request.targetId();
        Item item = null;
        if (request.targetType() == ReportTargetType.ITEM) {
            item = itemMapper.selectByIdForUpdate(request.targetId());
            if (item == null || item.getStatus() != ItemStatus.ON_SALE) {
                throw new BizException(HttpStatus.NOT_FOUND, "举报对象不存在");
            }
            targetOwnerId = item.getSellerId();
        }
        if (Objects.equals(targetOwnerId, reporterId)) {
            throw new BizException(HttpStatus.BAD_REQUEST, item == null ? "不能举报自己" : "不能举报自己发布的商品");
        }

        // 举报人行锁保护跨目标的每日限额和待处理查重。双方按主键排序，避免相互举报时反向加锁。
        boolean reporterFirst = reporterId < targetOwnerId;
        User first = userMapper.selectByIdForUpdate(Math.min(reporterId, targetOwnerId));
        User second = userMapper.selectByIdForUpdate(Math.max(reporterId, targetOwnerId));
        User reporter = reporterFirst ? first : second;
        User owner = reporterFirst ? second : first;
        if (reporter == null || reporter.getStatus() != UserStatus.ACTIVE) {
            throw new BizException(HttpStatus.FORBIDDEN, "账号当前不可用");
        }
        if (owner == null || owner.getStatus() != UserStatus.ACTIVE) {
            throw new BizException(HttpStatus.NOT_FOUND, "举报对象不存在");
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime startOfToday = now.toLocalDate().atStartOfDay();
        Long todayCount = reportMapper.selectCount(Wrappers.<Report>lambdaQuery()
                .eq(Report::getReporterId, reporterId)
                .ge(Report::getCreatedAt, startOfToday));
        if (todayCount != null && todayCount >= DAILY_LIMIT) {
            throw new BizException(HttpStatus.TOO_MANY_REQUESTS, "今日举报次数已达上限（5 次）");
        }
        Long pendingCount = reportMapper.selectCount(Wrappers.<Report>lambdaQuery()
                .eq(Report::getReporterId, reporterId)
                .eq(Report::getTargetType, request.targetType())
                .eq(Report::getTargetId, request.targetId())
                .eq(Report::getStatus, ReportStatus.PENDING));
        if (pendingCount != null && pendingCount > 0) {
            throw new BizException(HttpStatus.CONFLICT, "你已举报过该对象，请等待处理");
        }

        Report report = new Report();
        report.setReporterId(reporterId);
        report.setTargetType(request.targetType());
        report.setTargetId(request.targetId());
        report.setTargetOwnerId(targetOwnerId);
        report.setReason(request.reason());
        report.setDescription(description);
        report.setStatus(ReportStatus.PENDING);
        report.setCreatedAt(now);
        report.setUpdatedAt(now);
        reportMapper.insert(report);
        return toView(report, reporter, owner, null, item);
    }

    public PageResult<ReportView> listAdmin(ReportStatus status, ReportTargetType targetType, long page, long size) {
        long safePage = Math.max(1, page);
        long safeSize = Math.min(Math.max(1, size), MAX_PAGE_SIZE);
        LambdaQueryWrapper<Report> wrapper = Wrappers.<Report>lambdaQuery()
                .orderByDesc(Report::getCreatedAt)
                .orderByDesc(Report::getId);
        if (status != null) {
            wrapper.eq(Report::getStatus, status);
        }
        if (targetType != null) {
            wrapper.eq(Report::getTargetType, targetType);
        }
        Page<Report> result = reportMapper.selectPage(new Page<>(safePage, safeSize), wrapper);
        List<ReportView> items = result.getRecords().stream().map(this::toView).toList();
        return new PageResult<>(items, safePage, safeSize, result.getTotal());
    }

    @Transactional
    public ReportView review(Long adminId, Long reportId, ReportReviewRequest request) {
        Report report = reportId == null ? null : reportMapper.selectByIdForUpdate(reportId);
        if (report == null) {
            throw new BizException(HttpStatus.NOT_FOUND, "举报不存在");
        }
        if (Objects.equals(adminId, report.getReporterId()) || Objects.equals(adminId, report.getTargetOwnerId())) {
            throw new BizException(HttpStatus.FORBIDDEN, "不能处理与自己相关的举报");
        }
        if (report.getStatus() != ReportStatus.PENDING) {
            throw new BizException(HttpStatus.CONFLICT, "该举报已处理，不能重复审核");
        }
        if (request == null || request.decision() == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "请选择处理结果");
        }
        String note = request.note() == null ? "" : request.note().trim();
        if (note.isEmpty()) {
            throw new BizException(HttpStatus.BAD_REQUEST, "请填写处理说明");
        }
        if (note.length() > 300) {
            throw new BizException(HttpStatus.BAD_REQUEST, "处理说明不能超过 300 个字符");
        }
        boolean upheld = request.decision() == ReportDecision.UPHELD;
        LocalDateTime now = LocalDateTime.now();
        report.setStatus(upheld ? ReportStatus.UPHELD : ReportStatus.DISMISSED);
        report.setHandlerNote(note);
        report.setHandledBy(adminId);
        report.setHandledAt(now);
        report.setUpdatedAt(now);
        reportMapper.updateById(report);

        if (upheld) {
            creditService.adjust(report.getTargetOwnerId(), UPHELD_CREDIT_PENALTY,
                    CreditReason.REPORT_UPHELD, "REPORT", report.getId(), "REPORT:" + report.getId(),
                    "举报成立：管理员处理举报 #" + report.getId());
        }

        AdminAuditLog audit = new AdminAuditLog();
        audit.setAdminId(adminId);
        audit.setActionType("REPORT_REVIEW");
        audit.setTargetType("REPORT");
        audit.setTargetId(report.getId());
        audit.setDetail((upheld ? "UPHELD: " : "DISMISSED: ") + note);
        audit.setCreatedAt(now);
        adminAuditLogMapper.insert(audit);

        notificationService.send(report.getReporterId(), NotificationType.REPORT_HANDLED,
                "举报处理结果",
                (upheld ? "你提交的举报已被采纳，被举报用户信用分已按演示规则扣减。处理说明："
                        : "你提交的举报经核查未予采纳。处理说明：") + note,
                "/notifications");
        return toView(report);
    }

    private ReportView toView(Report report) {
        User reporter = userMapper.selectById(report.getReporterId());
        User owner = userMapper.selectById(report.getTargetOwnerId());
        User handler = report.getHandledBy() == null ? null : userMapper.selectById(report.getHandledBy());
        Item item = report.getTargetType() == ReportTargetType.ITEM ? itemMapper.selectById(report.getTargetId()) : null;
        return toView(report, reporter, owner, handler, item);
    }

    private ReportView toView(Report report, User reporter, User owner, User handler, Item item) {
        String targetTitle = switch (report.getTargetType()) {
            case ITEM -> item == null ? null : item.getTitle();
            case USER -> owner == null ? null : owner.getNickname();
        };
        return new ReportView(report.getId(), report.getReporterId(), reporter == null ? null : reporter.getNickname(),
                report.getTargetType(), report.getTargetId(), report.getTargetOwnerId(),
                owner == null ? null : owner.getNickname(), targetTitle, report.getReason(),
                report.getDescription(), report.getStatus(), report.getHandlerNote(), report.getHandledBy(),
                handler == null ? null : handler.getNickname(), report.getHandledAt(), report.getCreatedAt(),
                report.getUpdatedAt());
    }
}
