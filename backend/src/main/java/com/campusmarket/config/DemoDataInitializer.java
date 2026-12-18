package com.campusmarket.config;

import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campusmarket.domain.CampusStatus;
import com.campusmarket.domain.User;
import com.campusmarket.domain.UserRole;
import com.campusmarket.domain.UserStatus;
import com.campusmarket.mapper.UserMapper;
import com.campusmarket.security.HashingService;

/**
 * 本地/演示环境的种子账号。只在 app.demo-mode=true 且 app.seed-demo-data=true 时执行。
 * 密码仅用于演示，README 中公开；生产环境必须关闭开关。
 */
@Component
public class DemoDataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataInitializer.class);

    private final AppProperties appProperties;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final HashingService hashingService;

    public DemoDataInitializer(
            AppProperties appProperties,
            UserMapper userMapper,
            PasswordEncoder passwordEncoder,
            HashingService hashingService
    ) {
        this.appProperties = appProperties;
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.hashingService = hashingService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!appProperties.demoMode() || !appProperties.seedDemoData()) {
            return;
        }
        seedUser("admin@demo.edu.cn", "Admin@123456", "演示管理员", UserRole.ADMIN, CampusStatus.VERIFIED);
        seedUser("alice@demo.edu.cn", "Alice@123456", "林小满", UserRole.USER, CampusStatus.VERIFIED);
        seedUser("bob@demo.edu.cn", "Bob@123456", "陈小北", UserRole.USER, CampusStatus.UNVERIFIED);
        log.info("演示账号检查完成（密码见 README，生产环境请关闭 seed-demo-data）");
    }

    private void seedUser(String email, String rawPassword, String nickname, UserRole role, CampusStatus campusStatus) {
        Long count = userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getEmail, email));
        if (count > 0) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setNickname(nickname);
        user.setRole(role);
        user.setStatus(UserStatus.ACTIVE);
        user.setCampusStatus(campusStatus);
        user.setCreditScore(100);
        user.setSchool("示例大学");

        if (campusStatus == CampusStatus.VERIFIED) {
            String normalizedStudentId = role == UserRole.ADMIN ? "20200001" : "20230001";
            user.setStudentIdHash(hashingService.hashStudentId(normalizedStudentId));
            user.setStudentIdMasked(hashingService.maskStudentId(normalizedStudentId));
            user.setMajor(role == UserRole.ADMIN ? "平台运营（演示）" : "计算机科学与技术");
            user.setGrade("2023");
        }
        if (role == UserRole.USER) {
            user.setBio(campusStatus == CampusStatus.VERIFIED
                    ? "喜欢整理闲置，交易请走平台流程，仅演示用途。"
                    : "刚注册的新同学，正在准备校园认证。");
        }
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        userMapper.insert(user);
    }
}
