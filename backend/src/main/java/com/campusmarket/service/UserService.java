package com.campusmarket.service;

import java.time.LocalDateTime;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
        User user = userMapper.selectById(id);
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
        User user = requireById(userId);
        user.setNickname(request.nickname().trim());
        user.setSchool(clean(request.school()));
        user.setMajor(clean(request.major()));
        user.setGrade(clean(request.grade()));
        user.setBio(clean(request.bio()));
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        return toMe(user);
    }

    @Transactional
    public UserMe updateContact(Long userId, UpdateContactRequest request) {
        User user = requireById(userId);
        user.setContactWechat(clean(request.wechat()));
        user.setContactQq(clean(request.qq()));
        user.setContactPhone(clean(request.phone()));
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        return toMe(user);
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
