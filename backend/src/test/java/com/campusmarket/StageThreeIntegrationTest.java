package com.campusmarket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campusmarket.domain.AdminAuditLog;
import com.campusmarket.domain.PointsAccount;
import com.campusmarket.domain.PointsBucket;
import com.campusmarket.domain.PointsLedgerEntry;
import com.campusmarket.domain.PointsOwnerType;
import com.campusmarket.domain.PointsTransactionType;
import com.campusmarket.mapper.AdminAuditLogMapper;
import com.campusmarket.mapper.PointsAccountMapper;
import com.campusmarket.mapper.PointsLedgerEntryMapper;
import com.campusmarket.service.PointsLedgerService;
import com.jayway.jsonpath.JsonPath;

import jakarta.servlet.http.Cookie;

/**
 * 阶段三端到端测试：模拟积分账户与双分录账本、模拟充值/提现申请、
 * 管理员审核、冻结/解冻、可提现额度与请求幂等。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StageThreeIntegrationTest {

    private static final String PASSWORD = "Test@12345";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdminAuditLogMapper adminAuditLogMapper;

    @Autowired
    private PointsAccountMapper pointsAccountMapper;

    @Autowired
    private PointsLedgerEntryMapper pointsLedgerEntryMapper;

    @Autowired
    private PointsLedgerService pointsLedgerService;

    @Test
    void newUserStartsEmptyAndSeededDemoLedgerIsBalanced() throws Exception {
        SessionInfo newcomer = registerUser("积分新人");
        mockMvc.perform(get("/api/v1/points/me").session(newcomer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.available").value(0))
                .andExpect(jsonPath("$.data.frozen").value(0))
                .andExpect(jsonPath("$.data.total").value(0))
                .andExpect(jsonPath("$.data.withdrawable").value(0))
                .andExpect(jsonPath("$.data.settledIncome").value(0))
                .andExpect(jsonPath("$.data.pendingRecharge").value(0))
                .andExpect(jsonPath("$.data.pendingWithdraw").value(0))
                .andExpect(jsonPath("$.data.demoMode").value(true));

        mockMvc.perform(get("/api/v1/points/me"))
                .andExpect(status().isUnauthorized());

        // local 不是演示数据的唯一来源；test profile 也必须通过同一账本服务 seed 演示销售所得。
        SessionInfo alice = login("alice@demo.edu.cn", "Alice@123456");
        mockMvc.perform(get("/api/v1/points/me").session(alice.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.available").value(200))
                .andExpect(jsonPath("$.data.frozen").value(0))
                .andExpect(jsonPath("$.data.settledIncome").value(200))
                .andExpect(jsonPath("$.data.withdrawable").value(200))
                .andExpect(jsonPath("$.data.demoMode").value(true));

        assertLedgerBalanced();
    }

    @Test
    void rechargeIsCreditedOnlyAfterAdminApprovalAndNotWithdrawable() throws Exception {
        SessionInfo user = registerUser("充值用户");
        String clientRequestId = "recharge-" + randomToken();
        MvcResult created = mockMvc.perform(postJson(
                        "/api/v1/points/recharges",
                        amountJson(500L, clientRequestId),
                        fetchCsrf()
                ).session(user.session()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.amount").value(500))
                .andExpect(jsonPath("$.data.userEmail").value(user.email()))
                .andReturn();
        long requestId = dataId(created);

        // 申请本身只排队，不能先加余额。
        mockMvc.perform(get("/api/v1/points/me").session(user.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.available").value(0))
                .andExpect(jsonPath("$.data.pendingRecharge").value(500))
                .andExpect(jsonPath("$.data.withdrawable").value(0));

        SessionInfo admin = adminLogin();
        mockMvc.perform(get("/api/v1/admin/points/recharges")
                        .param("status", "PENDING")
                        .param("keyword", user.email())
                        .session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value((int) requestId))
                .andExpect(jsonPath("$.data.items[0].status").value("PENDING"));

        mockMvc.perform(postJson(
                        "/api/v1/admin/points/recharges/" + requestId + "/review",
                        "{\"decision\":\"APPROVE\"}",
                        fetchCsrf()
                ).session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"))
                .andExpect(jsonPath("$.data.reviewedBy").value((int) admin.userId()));

        mockMvc.perform(get("/api/v1/points/me").session(user.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.available").value(500))
                .andExpect(jsonPath("$.data.total").value(500))
                .andExpect(jsonPath("$.data.settledIncome").value(0))
                .andExpect(jsonPath("$.data.withdrawable").value(0))
                .andExpect(jsonPath("$.data.pendingRecharge").value(0));

        // 充值积分只能用于模拟消费/流转，不属于可提现的销售所得。
        mockMvc.perform(postJson(
                        "/api/v1/points/withdrawals",
                        amountJson(1L, "withdraw-" + randomToken()),
                        fetchCsrf()
                ).session(user.session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("可提现积分不足；充值积分不可提现"));

        MvcResult transactions = mockMvc.perform(get("/api/v1/points/transactions").session(user.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].type").value("RECHARGE"))
                .andExpect(jsonPath("$.data.items[0].entries[0].bucket").value("AVAILABLE"))
                .andExpect(jsonPath("$.data.items[0].entries[0].amount").value(500))
                .andReturn();
        List<Object> entries = JsonPath.read(
                transactions.getResponse().getContentAsString(StandardCharsets.UTF_8),
                "$.data.items[0].entries");
        assertEquals(1, entries.size(), "用户流水只能看到自己的账户分录，平台发行分录不可见");
        assertLedgerBalanced();
    }

    @Test
    void withdrawalFreezesThenRejectUnfreezesAndApprovalSettles() throws Exception {
        SessionInfo user = registerUser("提现用户");
        grantDemoSettlement(user.userId(), 300L);

        String firstClientId = "withdraw-" + randomToken();
        MvcResult first = mockMvc.perform(postJson(
                        "/api/v1/points/withdrawals",
                        amountJson(50L, firstClientId),
                        fetchCsrf()
                ).session(user.session()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.amount").value(50))
                .andReturn();
        long firstId = dataId(first);

        mockMvc.perform(get("/api/v1/points/me").session(user.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.available").value(250))
                .andExpect(jsonPath("$.data.frozen").value(50))
                .andExpect(jsonPath("$.data.total").value(300))
                .andExpect(jsonPath("$.data.withdrawable").value(250))
                .andExpect(jsonPath("$.data.pendingWithdraw").value(50));

        SessionInfo admin = adminLogin();
        mockMvc.perform(get("/api/v1/admin/points/withdrawals")
                        .param("status", "PENDING")
                        .param("keyword", user.email())
                        .session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value((int) firstId));

        // 驳回必须有原因；先验证校验，再真正驳回并解冻。
        mockMvc.perform(postJson(
                        "/api/v1/admin/points/withdrawals/" + firstId + "/review",
                        "{\"decision\":\"REJECT\"}",
                        fetchCsrf()
                ).session(admin.session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("驳回时必须填写驳回原因"));

        mockMvc.perform(postJson(
                        "/api/v1/admin/points/withdrawals/" + firstId + "/review",
                        "{\"decision\":\"REJECT\",\"reason\":\"请补充提现说明，演示驳回\"}",
                        fetchCsrf()
                ).session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.rejectReason").value("请补充提现说明，演示驳回"));

        mockMvc.perform(get("/api/v1/points/me").session(user.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.available").value(300))
                .andExpect(jsonPath("$.data.frozen").value(0))
                .andExpect(jsonPath("$.data.withdrawable").value(300))
                .andExpect(jsonPath("$.data.pendingWithdraw").value(0));

        String secondClientId = "withdraw-" + randomToken();
        MvcResult second = mockMvc.perform(postJson(
                        "/api/v1/points/withdrawals",
                        amountJson(80L, secondClientId),
                        fetchCsrf()
                ).session(user.session()))
                .andExpect(status().isCreated())
                .andReturn();
        long secondId = dataId(second);

        mockMvc.perform(postJson(
                        "/api/v1/admin/points/withdrawals/" + secondId + "/review",
                        "{\"decision\":\"APPROVE\"}",
                        fetchCsrf()
                ).session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        // 通过后冻结的 80 已离开用户体系（记入模拟发行账户），不应再回到可提现额度。
        mockMvc.perform(get("/api/v1/points/me").session(user.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.available").value(220))
                .andExpect(jsonPath("$.data.frozen").value(0))
                .andExpect(jsonPath("$.data.total").value(220))
                .andExpect(jsonPath("$.data.settledIncome").value(300))
                .andExpect(jsonPath("$.data.withdrawable").value(220));

        MvcResult transactions = mockMvc.perform(get("/api/v1/points/transactions").session(user.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(5))
                .andReturn();
        List<String> types = JsonPath.read(
                transactions.getResponse().getContentAsString(StandardCharsets.UTF_8),
                "$.data.items[*].type");
        assertTrue(types.containsAll(List.of(
                "DEMO_SALE_SETTLE", "WITHDRAW_FREEZE", "WITHDRAW_UNFREEZE", "WITHDRAW_SETTLE")),
                "流水应包含演示结算、冻结、解冻和提现完成：" + types);

        Long auditCount = adminAuditLogMapper.selectCount(new LambdaQueryWrapper<AdminAuditLog>()
                .eq(AdminAuditLog::getActionType, "WITHDRAW_REVIEW")
                .in(AdminAuditLog::getTargetId, firstId, secondId));
        assertEquals(2L, auditCount, "驳回和通过都应写入管理员审计日志");
        assertLedgerBalanced();
    }

    @Test
    void concurrentRechargesCompeteForOneRemainingSlot() throws Exception {
        SessionInfo user = registerUser("充值限额测试");
        SessionInfo other = login(user.email(), PASSWORD);
        String path = "/api/v1/points/recharges";
        for (int i = 0; i < 4; i++) {
            mockMvc.perform(postJson(path, amountJson(10L, "initial-" + i), fetchCsrf()).session(user.session()))
                    .andExpect(status().isCreated());
        }
        ConcurrentRequests.submit(mockMvc,
                postJson(path, amountJson(10L, "left"), fetchCsrf()).session(user.session()),
                postJson(path, amountJson(10L, "right"), fetchCsrf()).session(other.session()), 429);
        mockMvc.perform(get(path).session(user.session()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(5));
        mockMvc.perform(postJson(path, amountJson(10L, "initial-0"), fetchCsrf()).session(other.session()))
                .andExpect(status().isCreated());
        mockMvc.perform(get("/api/v1/points/me").session(user.session()))
                .andExpect(jsonPath("$.data.pendingRecharge").value(50))
                .andExpect(jsonPath("$.data.available").value(0));
    }

    @Test
    void concurrentRechargeRetriesReturnTheSameApplication() throws Exception {
        SessionInfo user = registerUser("并发重试");
        SessionInfo other = login(user.email(), PASSWORD);
        String path = "/api/v1/points/recharges";
        String body = amountJson(25L, "same-request");
        var results = ConcurrentRequests.submit(mockMvc,
                postJson(path, body, fetchCsrf()).session(user.session()),
                postJson(path, body, fetchCsrf()).session(other.session()), 201);
        assertEquals(dataId(results.get(0)), dataId(results.get(1)));
        mockMvc.perform(get(path).session(user.session()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1));
    }

    @Test
    void rechargeReviewIdempotencyPermissionsAndSelfReviewAreEnforced() throws Exception {
        SessionInfo user = registerUser("充值审核用户");
        String clientRequestId = "idem-recharge-" + randomToken();
        MvcResult first = mockMvc.perform(postJson(
                        "/api/v1/points/recharges",
                        amountJson(120L, clientRequestId),
                        fetchCsrf()
                ).session(user.session()))
                .andExpect(status().isCreated())
                .andReturn();
        long requestId = dataId(first);

        // 同一 clientRequestId、同一金额重放：返回同一条请求，不再新建。
        mockMvc.perform(postJson(
                        "/api/v1/points/recharges",
                        amountJson(120L, clientRequestId),
                        fetchCsrf()
                ).session(user.session()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value((int) requestId));

        mockMvc.perform(postJson(
                        "/api/v1/points/recharges",
                        amountJson(121L, clientRequestId),
                        fetchCsrf()
                ).session(user.session()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("同一请求编号不能用于不同金额的申请"));

        SessionInfo admin = adminLogin();
        mockMvc.perform(get("/api/v1/admin/points/recharges")
                        .param("status", "PENDING")
                        .param("keyword", user.email())
                        .session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1));

        mockMvc.perform(postJson(
                        "/api/v1/admin/points/recharges/" + requestId + "/review",
                        "{\"decision\":\"REJECT\"}",
                        fetchCsrf()
                ).session(admin.session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("驳回时必须填写驳回原因"));

        mockMvc.perform(postJson(
                        "/api/v1/admin/points/recharges/" + requestId + "/review",
                        "{\"decision\":\"REJECT\",\"reason\":\"用途说明不完整，演示驳回\"}",
                        fetchCsrf()
                ).session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.rejectReason").value("用途说明不完整，演示驳回"));

        // 已处理过的请求不能再次审核，驳回不产生入账分录。
        mockMvc.perform(postJson(
                        "/api/v1/admin/points/recharges/" + requestId + "/review",
                        "{\"decision\":\"APPROVE\"}",
                        fetchCsrf()
                ).session(admin.session()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("该充值申请已处理"));

        mockMvc.perform(get("/api/v1/points/me").session(user.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.available").value(0))
                .andExpect(jsonPath("$.data.total").value(0))
                .andExpect(jsonPath("$.data.pendingRecharge").value(0));

        // 普通用户不能读取管理端；写接口不带 CSRF 会先被拒绝。
        mockMvc.perform(get("/api/v1/admin/points/recharges").session(user.session()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/points/recharges")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(amountJson(10L, "no-csrf-" + randomToken()))
                        .session(user.session()))
                .andExpect(status().isForbidden());

        // 管理员也是用户；提交申请后不能审核自己的请求。
        MvcResult adminRequest = mockMvc.perform(postJson(
                        "/api/v1/points/recharges",
                        amountJson(77L, "admin-self-" + randomToken()),
                        fetchCsrf()
                ).session(admin.session()))
                .andExpect(status().isCreated())
                .andReturn();
        long adminRequestId = dataId(adminRequest);
        mockMvc.perform(postJson(
                        "/api/v1/admin/points/recharges/" + adminRequestId + "/review",
                        "{\"decision\":\"APPROVE\"}",
                        fetchCsrf()
                ).session(admin.session()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("不能审核自己的充值申请"));

        AdminAuditLog audit = adminAuditLogMapper.selectOne(new LambdaQueryWrapper<AdminAuditLog>()
                .eq(AdminAuditLog::getActionType, "RECHARGE_REVIEW")
                .eq(AdminAuditLog::getTargetId, requestId));
        assertNotNull(audit, "充值审核应写入审计日志");
        assertEquals("REJECT: 用途说明不完整，演示驳回", audit.getDetail());
        assertLedgerBalanced();
    }

    @Test
    void withdrawalIdempotencyQuotaAndPendingLimitAreEnforced() throws Exception {
        SessionInfo user = registerUser("提现边界用户");
        grantDemoSettlement(user.userId(), 200L);
        String clientRequestId = "withdraw-idem-" + randomToken();

        MvcResult first = mockMvc.perform(postJson(
                        "/api/v1/points/withdrawals",
                        amountJson(20L, clientRequestId),
                        fetchCsrf()
                ).session(user.session()))
                .andExpect(status().isCreated())
                .andReturn();
        long firstId = dataId(first);

        // 同一请求编号 + 同一金额重放不应再次冻结积分。
        mockMvc.perform(postJson(
                        "/api/v1/points/withdrawals",
                        amountJson(20L, clientRequestId),
                        fetchCsrf()
                ).session(user.session()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value((int) firstId));

        mockMvc.perform(get("/api/v1/points/me").session(user.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.available").value(180))
                .andExpect(jsonPath("$.data.frozen").value(20))
                .andExpect(jsonPath("$.data.withdrawable").value(180));

        mockMvc.perform(get("/api/v1/points/transactions").session(user.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2));

        mockMvc.perform(postJson(
                        "/api/v1/points/withdrawals",
                        amountJson(21L, clientRequestId),
                        fetchCsrf()
                ).session(user.session()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("同一请求编号不能用于不同金额的申请"));

        mockMvc.perform(postJson(
                        "/api/v1/points/withdrawals",
                        amountJson(0L, "zero-" + randomToken()),
                        fetchCsrf()
                ).session(user.session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("积分数量必须大于 0"));

        mockMvc.perform(postJson(
                        "/api/v1/points/withdrawals",
                        amountJson(100001L, "max-" + randomToken()),
                        fetchCsrf()
                ).session(user.session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("单次申请积分不能超过 100000"));

        mockMvc.perform(postJson(
                        "/api/v1/points/withdrawals",
                        amountJson(181L, "over-quota-" + randomToken()),
                        fetchCsrf()
                ).session(user.session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("可提现积分不足；充值积分不可提现"));

        for (int i = 0; i < 4; i++) {
            mockMvc.perform(postJson(
                            "/api/v1/points/withdrawals",
                            amountJson(1L, "pending-" + randomToken()),
                            fetchCsrf()
                    ).session(user.session()))
                    .andExpect(status().isCreated());
        }
        // 当前已有 5 条 PENDING；第 6 条应先被待审核申请上限拦住。
        mockMvc.perform(postJson(
                        "/api/v1/points/withdrawals",
                        amountJson(1L, "too-many-" + randomToken()),
                        fetchCsrf()
                ).session(user.session()))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value("待审核的积分申请过多，请稍后再试"));

        // 只有充值、没有销售所得的新用户，可提现额度为 0。
        SessionInfo empty = registerUser("无销售所得用户");
        mockMvc.perform(postJson(
                        "/api/v1/points/withdrawals",
                        amountJson(1L, "empty-" + randomToken()),
                        fetchCsrf()
                ).session(empty.session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("可提现积分不足；充值积分不可提现"));

        assertLedgerBalanced();
    }

    /**
     * 模拟结算：托管账户 → 用户可用账户。测试数据明确标记为 TEST，不参与真实订单。
     */
    private void grantDemoSettlement(long userId, long amount) {
        pointsLedgerService.post(
                "TEST_DEMO_SALE_SETTLE:" + userId + ":" + randomToken(),
                PointsTransactionType.DEMO_SALE_SETTLE,
                amount,
                "TEST",
                null,
                "测试专用：模拟销售结算（非真实订单）",
                List.of(
                        new PointsLedgerService.Posting(
                                PointsOwnerType.PLATFORM, 0L, PointsBucket.ESCROW, -amount),
                        new PointsLedgerService.Posting(
                                PointsOwnerType.USER, userId, PointsBucket.AVAILABLE, amount)
                ));
    }

    /**
     * 每一笔交易借贷和为 0；每个账户的当前余额等于其全部流水金额之和。
     */
    private void assertLedgerBalanced() {
        List<PointsLedgerEntry> entries = pointsLedgerEntryMapper.selectList(null);
        long entryTotal = entries.stream().mapToLong(entry -> entry.getAmount() == null ? 0L : entry.getAmount()).sum();
        assertEquals(0L, entryTotal, "全部分录金额之和必须为 0");

        Map<Long, Long> sumByAccount = entries.stream().collect(Collectors.groupingBy(
                PointsLedgerEntry::getAccountId,
                Collectors.summingLong(entry -> entry.getAmount() == null ? 0L : entry.getAmount())));
        List<PointsAccount> accounts = pointsAccountMapper.selectList(null);
        long balanceTotal = accounts.stream().mapToLong(account -> account.getBalance() == null ? 0L : account.getBalance()).sum();
        assertEquals(0L, balanceTotal, "全部积分账户余额之和必须为 0");

        for (PointsAccount account : accounts) {
            long expected = sumByAccount.getOrDefault(account.getId(), 0L);
            long actual = account.getBalance() == null ? 0L : account.getBalance();
            assertEquals(expected, actual, "账户余额必须等于流水累计：" + account.getId());
            if (account.getBucket() != PointsBucket.ISSUE) {
                assertTrue(actual >= 0L, "非发行账户余额不能为负：" + account.getId());
            }
        }
    }

    private SessionInfo registerUser(String nickname) throws Exception {
        String email = uniqueEmail();
        Csrf csrf = fetchCsrf();
        mockMvc.perform(postJson("/api/v1/auth/register", registerJson(email, PASSWORD, nickname), csrf))
                .andExpect(status().isCreated());
        return login(email, PASSWORD);
    }

    private SessionInfo adminLogin() throws Exception {
        return login("admin@demo.edu.cn", "Admin@123456");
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

    private long dataId(MvcResult result) throws Exception {
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        return ((Number) JsonPath.read(body, "$.data.id")).longValue();
    }

    private String amountJson(long amount, String clientRequestId) {
        if (clientRequestId == null) {
            return "{\"amount\":%d}".formatted(amount);
        }
        return "{\"amount\":%d,\"clientRequestId\":\"%s\"}".formatted(amount, clientRequestId);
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
        return "stage3-" + randomToken() + "@example.edu.cn";
    }

    private String randomToken() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }

    private record Csrf(String token, Cookie cookie) {
    }

    private record SessionInfo(MockHttpSession session, long userId, String email) {
    }
}
