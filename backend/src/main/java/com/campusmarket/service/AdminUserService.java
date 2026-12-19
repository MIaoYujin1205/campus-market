package com.campusmarket.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusmarket.common.BizException;
import com.campusmarket.common.PageResult;
import com.campusmarket.domain.AdminAuditLog;
import com.campusmarket.domain.User;
import com.campusmarket.domain.UserRole;
import com.campusmarket.domain.UserStatus;
import com.campusmarket.dto.UserDtos.AdminUserView;
import com.campusmarket.dto.UserDtos.UpdateUserStatusRequest;
import com.campusmarket.mapper.AdminAuditLogMapper;
import com.campusmarket.mapper.UserMapper;

@Service
public class AdminUserService {

    private final UserMapper userMapper;
    private final UserService userService;
    private final AdminAuditLogMapper adminAuditLogMapper;

    public AdminUserService(UserMapper userMapper, UserService userService, AdminAuditLogMapper adminAuditLogMapper) {
        this.userMapper = userMapper;
        this.userService = userService;
        this.adminAuditLogMapper = adminAuditLogMapper;
    }

    public PageResult<AdminUserView> list(long page, long size, String keyword) {
        long current = Math.max(1, page);
        long pageSize = Math.min(Math.max(1, size), 100);

        LambdaQueryWrapper<User> query = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            String search = keyword.trim();
            query.and(wrapper -> wrapper
                    .like(User::getNickname, search)
                    .or()
                    .like(User::getEmail, search));
        }
        query.orderByDesc(User::getCreatedAt).orderByDesc(User::getId);

        Page<User> result = userMapper.selectPage(new Page<>(current, pageSize), query);
        List<AdminUserView> items = result.getRecords().stream().map(userService::toAdminView).toList();
        return PageResult.of(items, current, pageSize, result.getTotal());
    }

    @Transactional
    public AdminUserView changeStatus(Long adminId, Long targetId, UpdateUserStatusRequest request) {
        if (adminId.equals(targetId)) {
            throw new BizException(HttpStatus.BAD_REQUEST, "不能修改自己的账号状态");
        }
        User target = userService.requireForUpdate(targetId);
        if (target.getRole() == UserRole.ADMIN) {
            throw new BizException(HttpStatus.FORBIDDEN, "不能修改管理员账号状态");
        }
        if (target.getStatus() == request.status()) {
            return userService.toAdminView(target);
        }

        String before = target.getStatus().name();
        target.setStatus(request.status());
        target.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(target);

        AdminAuditLog auditLog = new AdminAuditLog();
        auditLog.setAdminId(adminId);
        auditLog.setActionType("USER_STATUS_CHANGE");
        auditLog.setTargetType("USER");
        auditLog.setTargetId(targetId);
        auditLog.setDetail(before + " -> " + request.status().name());
        auditLog.setCreatedAt(LocalDateTime.now());
        adminAuditLogMapper.insert(auditLog);

        return userService.toAdminView(target);
    }
}
