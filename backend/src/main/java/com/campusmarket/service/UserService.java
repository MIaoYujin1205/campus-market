package com.campusmarket.service;

import java.time.LocalDateTime;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campusmarket.common.BizException;
import com.campusmarket.domain.User;
import com.campusmarket.domain.UserStatus;
import com.campusmarket.dto.UserDtos.AdminUserView;
import com.campusmarket.dto.UserDtos.PublicUserProfile;
import com.campusmarket.dto.UserDtos.UpdateContactRequest;
import com.campusmarket.dto.UserDtos.UpdateProfileRequest;
import com.campusmarket.dto.UserDtos.UserMe;
import com.campusmarket.mapper.UserMapper;

@Service
public class UserService {

    private final UserMapper userMapper;

    public UserService(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    public String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public User requireById(Long id) {
        return requireUser(userMapper.selectById(id));
    }

    // 供同一事务内的写操作使用，避免用旧资料覆盖封禁、认证或信用分变动。
    User requireForUpdate(Long id) {
        return requireUser(userMapper.selectByIdForUpdate(id));
    }

    User requireActiveForUpdate(Long id) {
        User user = requireForUpdate(id);
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new BizException(HttpStatus.FORBIDDEN, "账号当前不可用");
        }
        return user;
    }

    private User requireUser(User user) {
        if (user == null) {
            throw new BizException(HttpStatus.NOT_FOUND, "用户不存在");
        }
        return user;
    }

    @Transactional
    public UserMe getMe(Long id) {
        return toMe(requireById(id));
    }

    @Transactional
    public UserMe updateProfile(Long userId, UpdateProfileRequest request) {
        requireActiveForUpdate(userId);
        // PATCH 的可选字段未传或为 null 时保留原值，传空白字符串时显式写入 SQL NULL。
        userMapper.update(null, Wrappers.<User>lambdaUpdate()
                .eq(User::getId, userId)
                .set(User::getNickname, request.nickname().trim())
                .set(request.school() != null, User::getSchool, clean(request.school()))
                .set(request.major() != null, User::getMajor, clean(request.major()))
                .set(request.grade() != null, User::getGrade, clean(request.grade()))
                .set(request.bio() != null, User::getBio, clean(request.bio()))
                .set(User::getUpdatedAt, LocalDateTime.now()));
        return getMe(userId);
    }

    @Transactional
    public UserMe updateContact(Long userId, UpdateContactRequest request) {
        requireActiveForUpdate(userId);
        userMapper.update(null, Wrappers.<User>lambdaUpdate()
                .eq(User::getId, userId)
                .set(User::getContactWechat, clean(request.wechat()))
                .set(User::getContactQq, clean(request.qq()))
                .set(User::getContactPhone, clean(request.phone()))
                .set(User::getUpdatedAt, LocalDateTime.now()));
        return getMe(userId);
    }

    /**
     * 公开资料刻意不包含邮箱、学号、联系方式和账号状态，避免被爬取用于骚扰。
     */
    public PublicUserProfile publicProfile(Long id) {
        User user = userMapper.selectById(id);
        if (user == null || user.getStatus() != UserStatus.ACTIVE) {
            throw new BizException(HttpStatus.NOT_FOUND, "用户不存在");
        }
        return new PublicUserProfile(
                user.getId(),
                user.getNickname(),
                user.getCampusStatus(),
                user.getSchool(),
                user.getMajor(),
                user.getGrade(),
                user.getBio(),
                user.getCreditScore(),
                user.getCreatedAt()
        );
    }

    public UserMe toMe(User user) {
        return new UserMe(
                user.getId(),
                user.getEmail(),
                user.getNickname(),
                user.getRole(),
                user.getStatus(),
                user.getCampusStatus(),
                user.getStudentIdMasked(),
                user.getSchool(),
                user.getMajor(),
                user.getGrade(),
                user.getBio(),
                user.getCreditScore(),
                user.getContactWechat(),
                user.getContactQq(),
                user.getContactPhone(),
                user.getCreatedAt()
        );
    }

    public AdminUserView toAdminView(User user) {
        return new AdminUserView(
                user.getId(),
                user.getEmail(),
                user.getNickname(),
                user.getRole(),
                user.getStatus(),
                user.getCampusStatus(),
                user.getStudentIdMasked(),
                user.getSchool(),
                user.getCreditScore(),
                user.getCreatedAt()
        );
    }

    private String clean(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
