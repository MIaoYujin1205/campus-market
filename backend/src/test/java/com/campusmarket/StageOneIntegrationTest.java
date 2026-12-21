package com.campusmarket;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campusmarket.common.BizException;
import com.campusmarket.domain.AdminAuditLog;
import com.campusmarket.domain.CreditReason;
import com.campusmarket.domain.UserStatus;
import com.campusmarket.dto.UserDtos.UpdateContactRequest;
import com.campusmarket.dto.UserDtos.UpdateProfileRequest;
import com.campusmarket.dto.UserDtos.UpdateUserStatusRequest;
import com.campusmarket.mapper.AdminAuditLogMapper;
import com.campusmarket.service.AdminUserService;
import com.campusmarket.service.CreditService;
import com.campusmarket.service.UserService;
import com.jayway.jsonpath.JsonPath;

import jakarta.servlet.http.Cookie;

/**
 * 阶段一端到端测试：真实的 CookieCsrfTokenRepository 流程、Session 登录、
 * 资料更新、模拟校园认证、管理员权限与账号封禁。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StageOneIntegrationTest {

    private static final String PASSWORD = "Test@12345";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdminAuditLogMapper adminAuditLogMapper;

    @Autowired
    private TransactionTemplate transactions;

    @Autowired
    private UserService users;

    @Autowired
    private AdminUserService admins;

    @Autowired
    private CreditService credit;

    @Test
    void publicAndUnauthorizedResponsesEnforceBrowserPolicies() throws Exception {
        for (String path : List.of("/api/v1/auth/csrf", "/api/v1/auth/me")) {
            mockMvc.perform(get(path))
                    .andExpect(path.endsWith("/me") ? status().isUnauthorized() : status().isOk())
                    .andExpect(header().string("Referrer-Policy", "no-referrer"))
                    .andExpect(header().string("Content-Security-Policy", containsString("script-src 'self';")))
                    .andExpect(header().string("Content-Security-Policy", containsString("frame-ancestors 'none'")))
                    .andExpect(header().string("Content-Security-Policy", containsString("base-uri 'none'")));
        }
    }

    @Test
    void csrfEndpointReturnsTokenAndCookieAndRejectsUnsafeRequestWithoutToken() throws Exception {
        Csrf csrf = fetchCsrf();

        assertFalse(csrf.cookie().isHttpOnly(), "前端需要读取 XSRF-TOKEN Cookie");
        assertEquals(csrf.token(), csrf.cookie().getValue());
        assertTrue(csrf.token().length() >= 20);

        String body = registerJson(uniqueEmail(), PASSWORD, "无令牌同学");
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    void registerLoginProfileAndPublicPrivacyFlow() throws Exception {
        String email = uniqueEmail();
        register(email, PASSWORD, "测试同学");

        Csrf duplicateCsrf = fetchCsrf();
        mockMvc.perform(postJson("/api/v1/auth/register", registerJson(email, PASSWORD, "另一个人"), duplicateCsrf))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("该邮箱已注册"));

        Csrf wrongCsrf = fetchCsrf();
        mockMvc.perform(postJson("/api/v1/auth/login", loginJson(email, "Wrong@12345"), wrongCsrf))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("邮箱或密码错误，或账号不可用"));

        SessionInfo session = login(email, PASSWORD);

        mockMvc.perform(get("/api/v1/auth/me").session(session.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(email))
                .andExpect(jsonPath("$.data.role").value("USER"))
                .andExpect(jsonPath("$.data.campusStatus").value("UNVERIFIED"));

        Csrf profileCsrf = fetchCsrf();
        mockMvc.perform(patch("/api/v1/users/me")
                        .session(session.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nickname":"更新昵称","school":"示例大学","major":"软件工程","grade":"2024","bio":"喜欢二手书"}
                                """)
                        .cookie(profileCsrf.cookie())
                        .header("X-XSRF-TOKEN", profileCsrf.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nickname").value("更新昵称"))
                .andExpect(jsonPath("$.data.major").value("软件工程"));

        Csrf contactCsrf = fetchCsrf();
        mockMvc.perform(put("/api/v1/users/me/contact")
                        .session(session.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wechat":"wx_demo","qq":"123456","phone":"13800000000"}
                                """)
                        .cookie(contactCsrf.cookie())
                        .header("X-XSRF-TOKEN", contactCsrf.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.contactWechat").value("wx_demo"));

        mockMvc.perform(get("/api/v1/users/{id}", session.userId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nickname").value("更新昵称"))
                .andExpect(jsonPath("$.data.email").doesNotExist())
                .andExpect(jsonPath("$.data.contactWechat").doesNotExist())
                .andExpect(jsonPath("$.data.studentIdMasked").doesNotExist());

        mockMvc.perform(get("/api/v1/auth/me").session(session.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.contactPhone").value("13800000000"));
    }

    @Test
    void clearingOptionalProfileFieldsPersistsAndOmittedFieldsSurvive() throws Exception {
        SessionInfo user = registerAndLogin("资料测试");
        mockMvc.perform(patchJson("/api/v1/users/me", """
                {"nickname":"资料测试","school":"大学","major":"软件","grade":"2024","bio":"合成简介"}
                """, fetchCsrf()).session(user.session()))
                .andExpect(status().isOk());
        mockMvc.perform(patchJson("/api/v1/users/me", """
                {"nickname":"新昵称","major":"  ","grade":"","bio":""}
                """, fetchCsrf()).session(user.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.school").value("大学"));
        mockMvc.perform(get("/api/v1/users/{id}", user.userId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.school").value("大学"))
                .andExpect(jsonPath("$.data.major").doesNotExist())
                .andExpect(jsonPath("$.data.grade").doesNotExist())
                .andExpect(jsonPath("$.data.bio").doesNotExist());
    }

    @Test
    void staleProfileCannotUndoCommittedBan() throws Exception {
        SessionInfo user = registerAndLogin("并发资料");
        SessionInfo admin = login("admin@demo.edu.cn", "Admin@123456");
        // 让另一个事务在当前事务读取旧资料后提交，固定交错顺序，不依赖 sleep。
        BizException ex = assertThrows(BizException.class, () -> transactions.executeWithoutResult(status -> {
            assertEquals(UserStatus.ACTIVE, users.requireById(user.userId()).getStatus());
            runInOtherTransaction(() -> admins.changeStatus(admin.userId(), user.userId(),
                    new UpdateUserStatusRequest(UserStatus.BANNED)));
            users.updateProfile(user.userId(), new UpdateProfileRequest("并发改名", null, null, null, null));
        }));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertEquals(UserStatus.BANNED, users.requireById(user.userId()).getStatus());
        mockMvc.perform(get("/api/v1/auth/me").session(user.session())).andExpect(status().isUnauthorized());
    }

    @Test
    void staleContactUpdatePreservesCommittedCreditChange() throws Exception {
        SessionInfo user = registerAndLogin("并发联系");
        transactions.executeWithoutResult(status -> {
            assertEquals(100, users.requireById(user.userId()).getCreditScore());
            runInOtherTransaction(() -> credit.adjust(user.userId(), -5, CreditReason.REPORT_UPHELD,
                    "REPORT", user.userId(), "TEST:CREDIT:" + user.userId(), "并发积分测试"));
            users.updateContact(user.userId(), new UpdateContactRequest("new_contact", null, null));
        });
        var saved = users.getMe(user.userId());
        assertEquals("new_contact", saved.contactWechat());
        assertEquals(95, saved.creditScore());
    }

    private void runInOtherTransaction(Runnable action) {
        try (var executor = Executors.newSingleThreadExecutor()) {
            executor.submit(action).get(5, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new AssertionError("并发写入未完成", e);
        }
    }

    @Test
    void campusVerificationRejectsWrongCodeAndAcceptsCode() throws Exception {
        SessionInfo session = registerAndLogin("认证同学");
        String studentId = "S-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();

        Csrf codeCsrf = fetchCsrf();
        MvcResult codeResult = mockMvc.perform(postJson(
                        "/api/v1/campus/verification-codes",
                        "{\"studentId\":\"" + studentId + "\"}",
                        codeCsrf
                ).session(session.session()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.demoCode").isNotEmpty())
                .andReturn();

        String body = codeResult.getResponse().getContentAsString(StandardCharsets.UTF_8);
        long verificationId = ((Number) JsonPath.read(body, "$.data.verificationId")).longValue();
        String demoCode = JsonPath.read(body, "$.data.demoCode");
        assertTrue(demoCode.matches("\\d{6}"));

        String wrongCode = "000000".equals(demoCode) ? "111111" : "000000";
        Csrf wrongCsrf = fetchCsrf();
        mockMvc.perform(postJson(
                        "/api/v1/campus/verify",
                        "{\"verificationId\":" + verificationId + ",\"code\":\"" + wrongCode + "\"}",
                        wrongCsrf
                ).session(session.session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("验证码错误")));

        Csrf verifyCsrf = fetchCsrf();
        mockMvc.perform(postJson(
                        "/api/v1/campus/verify",
                        "{\"verificationId\":" + verificationId + ",\"code\":\"" + demoCode + "\"}",
                        verifyCsrf
                ).session(session.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.campusStatus").value("VERIFIED"))
                .andExpect(jsonPath("$.data.studentIdMasked").isNotEmpty());

        mockMvc.perform(get("/api/v1/auth/me").session(session.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.campusStatus").value("VERIFIED"));

        SessionInfo another = registerAndLogin("重复学号同学");
        Csrf anotherCsrf = fetchCsrf();
        mockMvc.perform(postJson(
                        "/api/v1/campus/verification-codes",
                        "{\"studentId\":\"" + studentId + "\"}",
                        anotherCsrf
                ).session(another.session()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("该学号已被其他账号认证"));
    }

    @Test
    void adminCanListAuditAndBanButCannotBanSelf() throws Exception {
        SessionInfo user = registerAndLogin("被管理同学");

        mockMvc.perform(get("/api/v1/admin/users").session(user.session()))
                .andExpect(status().isForbidden());

        SessionInfo admin = login("admin@demo.edu.cn", "Admin@123456");

        mockMvc.perform(get("/api/v1/admin/users")
                        .param("keyword", user.email())
                        .session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].email").value(user.email()))
                .andExpect(jsonPath("$.data.total").value(1));

        Csrf banCsrf = fetchCsrf();
        mockMvc.perform(patchJson(
                        "/api/v1/admin/users/" + user.userId() + "/status",
                        "{\"status\":\"BANNED\"}",
                        banCsrf
                ).session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("BANNED"));

        Long auditCount = adminAuditLogMapper.selectCount(new LambdaQueryWrapper<AdminAuditLog>()
                .eq(AdminAuditLog::getActionType, "USER_STATUS_CHANGE")
                .eq(AdminAuditLog::getTargetType, "USER")
                .eq(AdminAuditLog::getTargetId, user.userId()));
        assertEquals(1L, auditCount);

        Csrf selfCsrf = fetchCsrf();
        mockMvc.perform(patchJson(
                        "/api/v1/admin/users/" + admin.userId() + "/status",
                        "{\"status\":\"BANNED\"}",
                        selfCsrf
                ).session(admin.session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("不能修改自己的账号状态"));

        // 封禁后旧 Session 立即失效。
        mockMvc.perform(get("/api/v1/auth/me").session(user.session()))
                .andExpect(status().isUnauthorized());

        Csrf loginCsrf = fetchCsrf();
        mockMvc.perform(postJson("/api/v1/auth/login", loginJson(user.email(), PASSWORD), loginCsrf))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("邮箱或密码错误，或账号不可用"));
    }

    @Test
    void repeatedLoginFailuresAreThrottled() throws Exception {
        String email = uniqueEmail();
        register(email, PASSWORD, "限流同学");

        for (int i = 0; i < 5; i++) {
            Csrf csrf = fetchCsrf();
            mockMvc.perform(postJson("/api/v1/auth/login", loginJson(email, "Wrong@12345"), csrf))
                    .andExpect(status().isUnauthorized());
        }

        Csrf blockedCsrf = fetchCsrf();
        mockMvc.perform(postJson("/api/v1/auth/login", loginJson(email, PASSWORD), blockedCsrf))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value(containsString("登录失败次数过多")));
    }

    private void register(String email, String password, String nickname) throws Exception {
        Csrf csrf = fetchCsrf();
        mockMvc.perform(postJson("/api/v1/auth/register", registerJson(email, password, nickname), csrf))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.email").value(email));
    }

    private SessionInfo registerAndLogin(String nickname) throws Exception {
        String email = uniqueEmail();
        register(email, PASSWORD, nickname);
        return login(email, PASSWORD);
    }

    private SessionInfo login(String email, String password) throws Exception {
        Csrf csrf = fetchCsrf();
        MvcResult result = mockMvc.perform(postJson("/api/v1/auth/login", loginJson(email, password), csrf))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(email))
                .andReturn();

        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertNotNull(session, "登录成功后应创建 Session");

        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        long userId = ((Number) JsonPath.read(body, "$.data.id")).longValue();
        return new SessionInfo(session, userId, email);
    }

    private Csrf fetchCsrf() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.headerName").value("X-XSRF-TOKEN"))
                .andExpect(jsonPath("$.data.cookieName").value("XSRF-TOKEN"))
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andReturn();

        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        String token = JsonPath.read(body, "$.data.token");
        Cookie cookie = result.getResponse().getCookie("XSRF-TOKEN");
        assertNotNull(cookie, "应写入 XSRF-TOKEN Cookie");
        return new Csrf(token, cookie);
    }

    private MockHttpServletRequestBuilder postJson(String path, String json, Csrf csrf) {
        return post(path)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
                .cookie(csrf.cookie())
                .header("X-XSRF-TOKEN", csrf.token());
    }

    private MockHttpServletRequestBuilder patchJson(String path, String json, Csrf csrf) {
        return patch(path)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
                .cookie(csrf.cookie())
                .header("X-XSRF-TOKEN", csrf.token());
    }

    private String registerJson(String email, String password, String nickname) {
        return """
                {"email":"%s","password":"%s","nickname":"%s"}
                """.formatted(email, password, nickname);
    }

    private String loginJson(String email, String password) {
        return """
                {"email":"%s","password":"%s"}
                """.formatted(email, password);
    }

    private String uniqueEmail() {
        return "student-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10) + "@example.edu.cn";
    }

    private record Csrf(String token, Cookie cookie) {
    }

    private record SessionInfo(MockHttpSession session, long userId, String email) {
    }
}
