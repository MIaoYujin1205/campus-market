package com.campusmarket.config;

import java.time.LocalDateTime;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campusmarket.domain.CampusStatus;
import com.campusmarket.domain.PointsBucket;
import com.campusmarket.domain.PointsOwnerType;
import com.campusmarket.domain.PointsTransactionType;
import com.campusmarket.domain.User;
import com.campusmarket.domain.UserRole;
import com.campusmarket.domain.UserStatus;
import com.campusmarket.mapper.UserMapper;
import com.campusmarket.security.HashingService;
import com.campusmarket.service.PointsAccountService;
import com.campusmarket.service.PointsLedgerService;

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
    private final PointsAccountService pointsAccountService;
    private final PointsLedgerService pointsLedgerService;

    public DemoDataInitializer(
            AppProperties appProperties,
            UserMapper userMapper,
            PasswordEncoder passwordEncoder,
            HashingService hashingService,
            PointsAccountService pointsAccountService,
            PointsLedgerService pointsLedgerService
    ) {
        this.appProperties = appProperties;
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.hashingService = hashingService;
        this.pointsAccountService = pointsAccountService;
        this.pointsLedgerService = pointsLedgerService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!appProperties.demoMode() || !appProperties.seedDemoData()) {
            return;
        }
        seedUser("admin@demo.edu.cn", "Admin@123456", "演示管理员", UserRole.ADMIN, CampusStatus.VERIFIED);
        User alice = seedUser("alice@demo.edu.cn", "Alice@123456", "林小满", UserRole.USER, CampusStatus.VERIFIED);
        seedUser("bob@demo.edu.cn", "Bob@123456", "陈小北", UserRole.USER, CampusStatus.UNVERIFIED);
        seedDemoPoints(alice.getId());
        log.info("演示账号检查完成（密码见 README，生产环境请关闭 seed-demo-data）");
    }

    private User seedUser(String email, String rawPassword, String nickname, UserRole role, CampusStatus campusStatus) {
        User existing = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getEmail, email));
        if (existing != null) {
            pointsAccountService.ensureUserAccounts(existing.getId());
            return existing;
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
        pointsAccountService.ensureUserAccounts(user.getId());
        return user;
    }

    /**
     * 本地演示用积分。仅用于展示模拟充提与审核流程，不对应真实订单或真实资金。
     */
    private void seedDemoPoints(Long aliceId) {
        pointsLedgerService.post(
                "DEMO_SEED:FUNDING:V1",
                PointsTransactionType.DEMO_FUNDING,
                100_000L,
                "DEMO_SEED",
                null,
                "本地演示预置托管资金（仅模拟，无真实资金）",
                List.of(
                        new PointsLedgerService.Posting(
                                PointsOwnerType.PLATFORM, 0L, PointsBucket.ISSUE, -100_000L),
                        new PointsLedgerService.Posting(
                                PointsOwnerType.PLATFORM, 0L, PointsBucket.ESCROW, 100_000L)
                ));
        pointsLedgerService.post(
                "DEMO_SEED:SALE:ALICE:200",
                PointsTransactionType.DEMO_SALE_SETTLE,
                200L,
                "DEMO_SEED",
                null,
                "本地演示预置模拟销售所得（无真实订单，仅用于演示提现）",
                List.of(
                        new PointsLedgerService.Posting(
                                PointsOwnerType.PLATFORM, 0L, PointsBucket.ESCROW, -200L),
                        new PointsLedgerService.Posting(
                                PointsOwnerType.USER, aliceId, PointsBucket.AVAILABLE, 200L)
                ));
    }
}
