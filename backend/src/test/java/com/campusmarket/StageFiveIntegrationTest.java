package com.campusmarket;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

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

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campusmarket.domain.AdminAuditLog;
import com.campusmarket.domain.CreditReason;
import com.campusmarket.domain.CreditScoreLog;
import com.campusmarket.domain.Item;
import com.campusmarket.domain.ItemCondition;
import com.campusmarket.domain.ItemStatus;
import com.campusmarket.domain.Order;
import com.campusmarket.domain.PointsAccount;
import com.campusmarket.domain.PointsBucket;
import com.campusmarket.domain.PointsLedgerEntry;
import com.campusmarket.domain.PointsOwnerType;
import com.campusmarket.domain.PointsTransactionType;
import com.campusmarket.domain.Report;
import com.campusmarket.domain.ReportStatus;
import com.campusmarket.domain.Review;
import com.campusmarket.domain.User;
import com.campusmarket.domain.UserStatus;
import com.campusmarket.mapper.AdminAuditLogMapper;
import com.campusmarket.mapper.CategoryMapper;
import com.campusmarket.mapper.CreditScoreLogMapper;
import com.campusmarket.mapper.ItemMapper;
import com.campusmarket.mapper.OrderMapper;
import com.campusmarket.mapper.PointsAccountMapper;
import com.campusmarket.mapper.PointsLedgerEntryMapper;
import com.campusmarket.mapper.ReportMapper;
import com.campusmarket.mapper.ReviewMapper;
import com.campusmarket.mapper.UserMapper;
import com.campusmarket.service.PointsLedgerService;
import com.jayway.jsonpath.JsonPath;

import jakarta.servlet.http.Cookie;

/**
 * 阶段五端到端测试：评价与信用分、举报审核、站内通知及管理数据统计。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StageFiveIntegrationTest {

    private static final String PASSWORD = "Test@12345";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private ItemMapper itemMapper;

    @Autowired
    private CategoryMapper categoryMapper;

    @Autowired
    private OrderMapper orderMapper;

    @Autowired
    private ReviewMapper reviewMapper;

    @Autowired
    private CreditScoreLogMapper creditScoreLogMapper;

    @Autowired
    private ReportMapper reportMapper;

    @Autowired
    private AdminAuditLogMapper adminAuditLogMapper;

    @Autowired
    private PointsAccountMapper pointsAccountMapper;

    @Autowired
    private PointsLedgerEntryMapper pointsLedgerEntryMapper;

    @Autowired
    private PointsLedgerService pointsLedgerService;

    @Test
    void completedOrderSupportsTwoWayReviewsAndUpdatesCredit() throws Exception {
        SessionInfo seller = registerUser("评价卖家");
        SessionInfo buyer = registerUser("评价买家");
        grantDemoSettlement(buyer.userId(), 500L);
        long itemId = createOnSaleItem(seller.userId(), 100, "评价测试商品");
        long orderId = createCompletedOrder(buyer, seller, itemId);

        mockMvc.perform(get("/api/v1/orders/{id}", orderId).session(buyer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.buyerReviewed").value(false))
                .andExpect(jsonPath("$.data.sellerReviewed").value(false));

        MvcResult buyerReviewResult = mockMvc.perform(postJson(
                        "/api/v1/orders/" + orderId + "/review",
                        reviewRequestJson(5, "  包装完好，交付顺利  "), fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderId").value(orderId))
                .andExpect(jsonPath("$.data.reviewerId").value(buyer.userId()))
                .andExpect(jsonPath("$.data.reviewerNickname").value("评价买家"))
                .andExpect(jsonPath("$.data.revieweeId").value(seller.userId()))
                .andExpect(jsonPath("$.data.revieweeNickname").value("评价卖家"))
                .andExpect(jsonPath("$.data.rating").value(5))
                .andExpect(jsonPath("$.data.content").value("包装完好，交付顺利"))
                .andReturn();
        long buyerReviewId = dataId(buyerReviewResult);

        mockMvc.perform(get("/api/v1/orders/{id}", orderId).session(buyer.session()))
                .andExpect(jsonPath("$.data.buyerReviewed").value(true))
                .andExpect(jsonPath("$.data.sellerReviewed").value(false));
        mockMvc.perform(postJson("/api/v1/orders/" + orderId + "/review",
                        reviewRequestJson(5, "重复评价"), fetchCsrf()).session(buyer.session()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("您已评价过该订单"));
        assertEquals(101, userMapper.selectById(seller.userId()).getCreditScore());

        // 公开评价列表无需登录即可访问。
        mockMvc.perform(get("/api/v1/users/{id}/reviews", seller.userId())
                        .param("page", "1").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").value(seller.userId()))
                .andExpect(jsonPath("$.data.reviewCount").value(1))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.averageRating").value(5.0))
                .andExpect(jsonPath("$.data.items[0].id").value(buyerReviewId))
                .andExpect(jsonPath("$.data.items[0].reviewerNickname").value("评价买家"))
                .andExpect(jsonPath("$.data.items[0].content").value("包装完好，交付顺利"));

        MvcResult sellerReviewResult = mockMvc.perform(postJson(
                        "/api/v1/orders/" + orderId + "/review",
                        reviewRequestJson(1, "描述与实物不符"), fetchCsrf())
                        .session(seller.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderId").value(orderId))
                .andExpect(jsonPath("$.data.reviewerId").value(seller.userId()))
                .andExpect(jsonPath("$.data.revieweeId").value(buyer.userId()))
                .andExpect(jsonPath("$.data.rating").value(1))
                .andReturn();
        long sellerReviewId = dataId(sellerReviewResult);

        mockMvc.perform(get("/api/v1/orders/{id}", orderId).session(buyer.session()))
                .andExpect(jsonPath("$.data.buyerReviewed").value(true))
                .andExpect(jsonPath("$.data.sellerReviewed").value(true));
        assertEquals(101, userMapper.selectById(seller.userId()).getCreditScore());
        assertEquals(98, userMapper.selectById(buyer.userId()).getCreditScore());

        List<CreditScoreLog> sellerLogs = creditLogsFor(seller.userId());
        assertEquals(1, sellerLogs.size());
        CreditScoreLog sellerLog = sellerLogs.get(0);
        assertEquals(1, sellerLog.getDelta());
        assertEquals(CreditReason.REVIEW_RECEIVED, sellerLog.getReason());
        assertEquals("REVIEW", sellerLog.getReferenceType());
        assertEquals(buyerReviewId, sellerLog.getReferenceId());
        assertEquals("REVIEW:" + buyerReviewId, sellerLog.getIdempotencyKey());
        assertEquals(100, sellerLog.getScoreBefore());
        assertEquals(101, sellerLog.getScoreAfter());

        List<CreditScoreLog> buyerLogs = creditLogsFor(buyer.userId());
        assertEquals(1, buyerLogs.size());
        CreditScoreLog buyerLog = buyerLogs.get(0);
        assertEquals(-2, buyerLog.getDelta());
        assertEquals(CreditReason.REVIEW_RECEIVED, buyerLog.getReason());
        assertEquals("REVIEW:" + sellerReviewId, buyerLog.getIdempotencyKey());
        assertEquals(100, buyerLog.getScoreBefore());
        assertEquals(98, buyerLog.getScoreAfter());

        mockMvc.perform(get("/api/v1/users/me/credit")
                        .param("page", "1").param("size", "10").session(seller.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").value(seller.userId()))
                .andExpect(jsonPath("$.data.creditScore").value(101))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].delta").value(1))
                .andExpect(jsonPath("$.data.items[0].scoreBefore").value(100))
                .andExpect(jsonPath("$.data.items[0].scoreAfter").value(101))
                .andExpect(jsonPath("$.data.items[0].reason").value("REVIEW_RECEIVED"))
                .andExpect(jsonPath("$.data.items[0].referenceType").value("REVIEW"))
                .andExpect(jsonPath("$.data.items[0].referenceId").value(buyerReviewId));
        mockMvc.perform(get("/api/v1/users/me/credit").session(buyer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.creditScore").value(98))
                .andExpect(jsonPath("$.data.items[0].delta").value(-2))
                .andExpect(jsonPath("$.data.items[0].referenceId").value(sellerReviewId));
        mockMvc.perform(get("/api/v1/users/me/credit"))
                .andExpect(status().isUnauthorized());

        // 双方各收到 3 条未读通知：订单事件 2 条 + 收到评价 1 条。
        mockMvc.perform(get("/api/v1/notifications/unread-count").session(buyer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(3));
        mockMvc.perform(get("/api/v1/notifications/unread-count").session(seller.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(3));
        mockMvc.perform(get("/api/v1/notifications").param("size", "20").session(seller.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(3))
                .andExpect(jsonPath("$.data.items[0].type").value("REVIEW_RECEIVED"));
        assertLedgerBalanced();
    }

    @Test
    void reviewRequiresCompletedOrderAndValidInput() throws Exception {
        SessionInfo seller = registerUser("评价校验卖家");
        SessionInfo buyer = registerUser("评价校验买家");
        SessionInfo outsider = registerUser("评价校验路人");
        grantDemoSettlement(buyer.userId(), 200L);
        long itemId = createOnSaleItem(seller.userId(), 50, "评价校验商品");
        long orderId = createOrder(buyer, itemId);
        String reviewUrl = "/api/v1/orders/" + orderId + "/review";

        mockMvc.perform(postJson(reviewUrl, reviewRequestJson(5, "还没完成"), fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("订单完成后才能评价"));
        mockMvc.perform(postWithCsrf("/api/v1/orders/" + orderId + "/pay", fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isOk());
        mockMvc.perform(postWithCsrf("/api/v1/orders/" + orderId + "/deliver", fetchCsrf())
                        .session(seller.session()))
                .andExpect(status().isOk());
        mockMvc.perform(postJson(reviewUrl, reviewRequestJson(5, "还没确认"), fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("订单完成后才能评价"));
        mockMvc.perform(postWithCsrf("/api/v1/orders/" + orderId + "/confirm", fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isOk());

        mockMvc.perform(postJson(reviewUrl, reviewRequestJson(5, "路人评价"), fetchCsrf())
                        .session(outsider.session()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("只有订单交易双方可以评价"));
        mockMvc.perform(postJson(reviewUrl, reviewRequestJson(5, "匿名评价"), fetchCsrf()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(postJson(reviewUrl, "{\"content\":\"缺少评分\"}", fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("请选择评分"));
        mockMvc.perform(postJson(reviewUrl, reviewRequestJson(0, "低于一星"), fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("评分必须在 1 到 5 星之间"));
        mockMvc.perform(postJson(reviewUrl, reviewRequestJson(6, "高于五星"), fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("评分必须在 1 到 5 星之间"));
        mockMvc.perform(postJson(reviewUrl, reviewRequestJson(4, "a".repeat(301)), fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("评价内容不能超过 300 个字符"));
        assertEquals(0L, reviewMapper.selectCount(Wrappers.<Review>lambdaQuery()
                .eq(Review::getOrderId, orderId)));

        // 3 星不改变信用分；纯空白评价内容会被归一为 null，不写入 JSON。
        mockMvc.perform(postJson(reviewUrl, reviewRequestJson(3, "   "), fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rating").value(3))
                .andExpect(jsonPath("$.data.content").doesNotExist());
        assertEquals(100, userMapper.selectById(seller.userId()).getCreditScore());
        List<CreditScoreLog> logs = creditLogsFor(seller.userId());
        assertEquals(1, logs.size());
        assertEquals(0, logs.get(0).getDelta());
        assertEquals(100, logs.get(0).getScoreBefore());
        assertEquals(100, logs.get(0).getScoreAfter());
        mockMvc.perform(postJson(reviewUrl, reviewRequestJson(3, "重复"), fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("您已评价过该订单"));
        mockMvc.perform(get("/api/v1/users/99999999/reviews"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("用户不存在"));
        assertLedgerBalanced();
    }

    @Test
    void hiddenItemsCannotBeReportedOrDiscloseTheirTitles() throws Exception {
        SessionInfo seller = registerUser("非公开卖家");
        SessionInfo reporter = registerUser("可见性测试");
        long id = createOnSaleItem(seller.userId(), 20, "非公开标题");
        for (ItemStatus state : ItemStatus.values()) {
            if (state == ItemStatus.ON_SALE) {
                continue;
            }
            itemMapper.update(null, Wrappers.<Item>lambdaUpdate()
                    .eq(Item::getId, id).set(Item::getStatus, state));
            assertReportTargetHidden(reporter, "ITEM", id);
        }
        assertEquals(0L, countReports(reporter));
    }

    @Test
    void bannedUsersAndTheirListingsCannotBeReported() throws Exception {
        SessionInfo seller = registerUser("封禁卖家");
        SessionInfo reporter = registerUser("封禁可见性");
        long id = createOnSaleItem(seller.userId(), 30, "封禁后不可见");
        userMapper.update(null, Wrappers.<User>lambdaUpdate()
                .eq(User::getId, seller.userId()).set(User::getStatus, UserStatus.BANNED));
        assertReportTargetHidden(reporter, "USER", seller.userId());
        assertReportTargetHidden(reporter, "ITEM", id);
        assertEquals(0L, countReports(reporter));
    }

    private void assertReportTargetHidden(SessionInfo reporter, String type, long id) throws Exception {
        mockMvc.perform(postJson("/api/v1/reports", reportJson(type, id, "OTHER", "校验举报对象是否可见"),
                        fetchCsrf()).session(reporter.session()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("举报对象不存在"))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @Test
    void concurrentReportsKeepOnePendingAndAllowResubmissionAfterReview() throws Exception {
        SessionInfo reporter = registerUser("举报并发去重");
        SessionInfo other = login(reporter.email(), PASSWORD);
        SessionInfo target = registerUser("被举报同学");
        String body = reportJson("USER", target.userId(), "OTHER", "并发提交举报的说明");
        var results = ConcurrentRequests.submit(mockMvc,
                postJson("/api/v1/reports", body, fetchCsrf()).session(reporter.session()),
                postJson("/api/v1/reports", body, fetchCsrf()).session(other.session()), 409);
        assertEquals(1L, countReports(reporter));
        long reportId = dataId(results.get(0));
        mockMvc.perform(postJson("/api/v1/admin/reports/" + reportId + "/review",
                        reportReviewJson("DISMISSED", "本次证据不足"), fetchCsrf()).session(adminLogin().session()))
                .andExpect(status().isOk());
        mockMvc.perform(postJson("/api/v1/reports", body, fetchCsrf()).session(other.session()))
                .andExpect(status().isCreated());
        assertEquals(2L, countReports(reporter));
    }

    @Test
    void usersCanReportEachOtherConcurrently() throws Exception {
        SessionInfo left = registerUser("互相举报甲");
        SessionInfo right = registerUser("互相举报乙");
        ConcurrentRequests.submit(mockMvc,
                postJson("/api/v1/reports", reportJson("USER", right.userId(), "OTHER", "甲提交的举报说明"),
                        fetchCsrf()).session(left.session()),
                postJson("/api/v1/reports", reportJson("USER", left.userId(), "OTHER", "乙提交的举报说明"),
                        fetchCsrf()).session(right.session()), 201);
        assertEquals(1L, countReports(left));
        assertEquals(1L, countReports(right));
    }

    @Test
    void offShelfItemsBlockNewReportsButExistingReportsRemainReviewable() throws Exception {
        SessionInfo seller = registerUser("下架卖家");
        SessionInfo reporter = registerUser("下架前举报");
        long id = createOnSaleItem(seller.userId(), 30, "下架前公开标题");
        var created = mockMvc.perform(postJson("/api/v1/reports",
                        reportJson("ITEM", id, "OTHER", "在售期间提交的举报"), fetchCsrf()).session(reporter.session()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.targetTitle").value(containsString("下架前公开标题")))
                .andReturn();
        itemMapper.update(null, Wrappers.<Item>lambdaUpdate()
                .eq(Item::getId, id).set(Item::getStatus, ItemStatus.OFF_SHELF));
        assertReportTargetHidden(reporter, "ITEM", id);
        mockMvc.perform(postJson("/api/v1/admin/reports/" + dataId(created) + "/review",
                        reportReviewJson("DISMISSED", "已核查历史举报"), fetchCsrf()).session(adminLogin().session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DISMISSED"));
        assertEquals(1L, countReports(reporter));
    }

    @Test
    void concurrentReportsOnDifferentTargetsShareTheDailyLimit() throws Exception {
        SessionInfo reporter = registerUser("每日举报限额");
        SessionInfo other = login(reporter.email(), PASSWORD);
        SessionInfo seller = registerUser("目标卖家");
        SessionInfo target = registerUser("另一个目标");
        for (int i = 0; i < 4; i++) {
            long id = createOnSaleItem(seller.userId(), 20, "限额测试");
            mockMvc.perform(postJson("/api/v1/reports", reportJson("ITEM", id, "OTHER", "每日额度内的举报"),
                            fetchCsrf()).session(reporter.session()))
                    .andExpect(status().isCreated());
        }
        long item = createOnSaleItem(seller.userId(), 20, "争用最后一个名额");
        ConcurrentRequests.submit(mockMvc,
                postJson("/api/v1/reports", reportJson("ITEM", item, "OTHER", "并发举报商品测试"),
                        fetchCsrf()).session(reporter.session()),
                postJson("/api/v1/reports", reportJson("USER", target.userId(), "OTHER", "并发举报用户测试"),
                        fetchCsrf()).session(other.session()), 429);
        assertEquals(5L, countReports(reporter));
    }

    private long countReports(SessionInfo reporter) {
        return reportMapper.selectCount(Wrappers.<Report>lambdaQuery().eq(Report::getReporterId, reporter.userId()));
    }

    @Test
    void reportCreationValidatesTargetAndEnforcesDailyLimit() throws Exception {
        SessionInfo seller = registerUser("被举报卖家");
        SessionInfo reporter = registerUser("举报人");
        long firstItem = createOnSaleItem(seller.userId(), 100, "举报测试商品");

        mockMvc.perform(postJson("/api/v1/reports",
                        reportJson("ITEM", firstItem, "OTHER", "   "), fetchCsrf())
                .session(reporter.session()))
                .andExpect(status().isBadRequest())
                // 空白说明同时触发 @NotBlank 和 @Size，两个错误的拼接顺序不稳定；
                // 只断言与长度约束有关的稳定片段，避免依赖字段错误的遍历顺序。
                .andExpect(jsonPath("$.message").value(containsString("举报说明需为 5 到 500 个字符")));
        mockMvc.perform(postJson("/api/v1/reports",
                        reportJson("ITEM", firstItem, "OTHER", "太短"), fetchCsrf())
                        .session(reporter.session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("举报说明需为 5 到 500 个字符"));
        mockMvc.perform(postJson("/api/v1/reports",
                        reportJson("ITEM", firstItem, "OTHER", "举报自己的商品"), fetchCsrf())
                        .session(seller.session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("不能举报自己发布的商品"));
        mockMvc.perform(postJson("/api/v1/reports",
                        reportJson("USER", reporter.userId(), "OTHER", "举报自己账号"), fetchCsrf())
                        .session(reporter.session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("不能举报自己"));
        mockMvc.perform(postJson("/api/v1/reports",
                        reportJson("ITEM", 99999999L, "OTHER", "不存在的商品举报"), fetchCsrf())
                        .session(reporter.session()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("举报对象不存在"));
        mockMvc.perform(postJson("/api/v1/reports",
                        reportJson("USER", 99999999L, "OTHER", "不存在的用户举报"), fetchCsrf())
                        .session(reporter.session()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("举报对象不存在"));
        assertEquals(0L, reportMapper.selectCount(Wrappers.<Report>lambdaQuery()
                .eq(Report::getReporterId, reporter.userId())));

        MvcResult firstResult = mockMvc.perform(postJson("/api/v1/reports",
                        reportJson("ITEM", firstItem, "OTHER", "  商品描述与实物明显不符，请管理员核查。  "),
                        fetchCsrf()).session(reporter.session()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.reporterId").value(reporter.userId()))
                .andExpect(jsonPath("$.data.targetOwnerId").value(seller.userId()))
                .andExpect(jsonPath("$.data.targetType").value("ITEM"))
                .andExpect(jsonPath("$.data.targetId").value(firstItem))
                .andExpect(jsonPath("$.data.reason").value("OTHER"))
                .andExpect(jsonPath("$.data.description").value("商品描述与实物明显不符，请管理员核查。"))
                .andReturn();
        long firstReportId = dataId(firstResult);
        Report firstSaved = reportMapper.selectById(firstReportId);
        assertEquals(ReportStatus.PENDING, firstSaved.getStatus());
        assertEquals("商品描述与实物明显不符，请管理员核查。", firstSaved.getDescription());

        mockMvc.perform(postJson("/api/v1/reports",
                        reportJson("ITEM", firstItem, "OTHER", "重复举报同一待处理目标。"), fetchCsrf())
                        .session(reporter.session()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("你已举报过该对象，请等待处理"));

        for (int i = 1; i < 5; i++) {
            long extraItem = createOnSaleItem(seller.userId(), 10 + i, "举报配额商品" + i);
            mockMvc.perform(postJson("/api/v1/reports",
                            reportJson("ITEM", extraItem, "FAKE_DESCRIPTION", "举报配额内的第 " + (i + 1) + " 条说明。"),
                            fetchCsrf()).session(reporter.session()))
                    .andExpect(status().isCreated());
        }
        long sixthItem = createOnSaleItem(seller.userId(), 20, "举报超额商品");
        mockMvc.perform(postJson("/api/v1/reports",
                        reportJson("ITEM", sixthItem, "OTHER", "超过今日五次上限后的额外举报。"), fetchCsrf())
                        .session(reporter.session()))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value("今日举报次数已达上限（5 次）"));
        assertEquals(5L, reportMapper.selectCount(Wrappers.<Report>lambdaQuery()
                .eq(Report::getReporterId, reporter.userId())));

        SessionInfo admin = adminLogin();
        mockMvc.perform(get("/api/v1/admin/reports").session(reporter.session()))
                .andExpect(status().isForbidden());
        MvcResult listResult = mockMvc.perform(get("/api/v1/admin/reports")
                        .param("status", "PENDING").param("targetType", "ITEM")
                        .param("page", "1").param("size", "100").session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(1))
                .andReturn();
        @SuppressWarnings("unchecked")
        List<Number> listedIds = (List<Number>) JsonPath.read(
                listResult.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.data.items[*].id");
        assertTrue(listedIds.stream().anyMatch(id -> id.longValue() == firstReportId));
    }

    @Test
    void adminReportReviewAppliesCreditAuditAndNotificationAndBlocksSelfReview() throws Exception {
        SessionInfo reporter = registerUser("举报审核人");
        SessionInfo seller = registerUser("举报审核卖家");
        long itemId = createOnSaleItem(seller.userId(), 80, "举报审核测试商品");
        MvcResult created = mockMvc.perform(postJson("/api/v1/reports",
                        reportJson("ITEM", itemId, "FRAUD", "商品描述与图片严重不符，请管理员核查。"), fetchCsrf())
                        .session(reporter.session()))
                .andExpect(status().isCreated())
                .andReturn();
        long reportId = dataId(created);
        SessionInfo admin = adminLogin();
        String reviewUrl = "/api/v1/admin/reports/" + reportId + "/review";

        mockMvc.perform(postJson(reviewUrl, reportReviewJson("UPHELD", "   "), fetchCsrf())
                        .session(admin.session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("请填写处理说明"));
        mockMvc.perform(postJson(reviewUrl, "{\"note\":\"没有选择结果\"}", fetchCsrf())
                        .session(admin.session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("请选择处理结果"));
        String upheldNote = "核实商品描述与图片严重不符，按演示规则处理。";
        mockMvc.perform(postJson(reviewUrl, reportReviewJson("UPHELD", upheldNote), fetchCsrf())
                        .session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("UPHELD"))
                .andExpect(jsonPath("$.data.handlerNote").value(upheldNote))
                .andExpect(jsonPath("$.data.handledBy").value(admin.userId()))
                .andExpect(jsonPath("$.data.handledAt").exists());
        assertEquals(95, userMapper.selectById(seller.userId()).getCreditScore());
        List<CreditScoreLog> sellerLogs = creditLogsFor(seller.userId());
        assertEquals(1, sellerLogs.size());
        CreditScoreLog creditLog = sellerLogs.get(0);
        assertEquals(-5, creditLog.getDelta());
        assertEquals(100, creditLog.getScoreBefore());
        assertEquals(95, creditLog.getScoreAfter());
        assertEquals(CreditReason.REPORT_UPHELD, creditLog.getReason());
        assertEquals("REPORT", creditLog.getReferenceType());
        assertEquals(reportId, creditLog.getReferenceId());
        assertEquals("REPORT:" + reportId, creditLog.getIdempotencyKey());
        assertEquals("举报成立：管理员处理举报 #" + reportId, creditLog.getNote());

        List<AdminAuditLog> audits = adminAuditLogMapper.selectList(Wrappers.<AdminAuditLog>lambdaQuery()
                .eq(AdminAuditLog::getAdminId, admin.userId())
                .eq(AdminAuditLog::getActionType, "REPORT_REVIEW")
                .eq(AdminAuditLog::getTargetType, "REPORT")
                .eq(AdminAuditLog::getTargetId, reportId));
        assertEquals(1, audits.size());
        assertEquals("UPHELD: " + upheldNote, audits.get(0).getDetail());
        mockMvc.perform(get("/api/v1/notifications").session(reporter.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].type").value("REPORT_HANDLED"))
                .andExpect(jsonPath("$.data.items[0].title").value("举报处理结果"))
                .andExpect(jsonPath("$.data.items[0].link").value("/notifications"))
                .andExpect(jsonPath("$.data.items[0].readAt").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].content").value(containsString("已被采纳")))
                .andExpect(jsonPath("$.data.items[0].content").value(containsString(upheldNote)));

        mockMvc.perform(postJson(reviewUrl, reportReviewJson("UPHELD", "重复审核"), fetchCsrf())
                        .session(admin.session()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("该举报已处理，不能重复审核"));
        assertEquals(95, userMapper.selectById(seller.userId()).getCreditScore());
        assertEquals(1, creditLogsFor(seller.userId()).size());
        assertEquals(1L, adminAuditLogMapper.selectCount(Wrappers.<AdminAuditLog>lambdaQuery()
                .eq(AdminAuditLog::getActionType, "REPORT_REVIEW")
                .eq(AdminAuditLog::getTargetType, "REPORT")
                .eq(AdminAuditLog::getTargetId, reportId)));

        // 管理员可以在第二个举报中驳回：不扣信用分，但仍写审计并通知举报人。
        long secondItem = createOnSaleItem(seller.userId(), 30, "举报驳回测试商品");
        MvcResult dismissedResult = mockMvc.perform(postJson("/api/v1/reports",
                        reportJson("ITEM", secondItem, "OTHER", "请求管理员核查该商品的描述问题。"), fetchCsrf())
                        .session(reporter.session()))
                .andExpect(status().isCreated())
                .andReturn();
        long dismissedReportId = dataId(dismissedResult);
        mockMvc.perform(postJson("/api/v1/admin/reports/" + dismissedReportId + "/review",
                        reportReviewJson("DISMISSED", "证据不足，未予采纳。"), fetchCsrf())
                        .session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DISMISSED"))
                .andExpect(jsonPath("$.data.handlerNote").value("证据不足，未予采纳。"));
        assertEquals(95, userMapper.selectById(seller.userId()).getCreditScore());
        assertEquals(1, creditLogsFor(seller.userId()).size());
        assertEquals(1L, adminAuditLogMapper.selectCount(Wrappers.<AdminAuditLog>lambdaQuery()
                .eq(AdminAuditLog::getActionType, "REPORT_REVIEW")
                .eq(AdminAuditLog::getTargetType, "REPORT")
                .eq(AdminAuditLog::getTargetId, dismissedReportId)));
        mockMvc.perform(get("/api/v1/notifications").session(reporter.session()))
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items[0].type").value("REPORT_HANDLED"))
                .andExpect(jsonPath("$.data.items[0].content").value(containsString("未予采纳")));

        // 管理员不能处理被举报对象归自己所有的举报。
        long adminItem = createOnSaleItem(admin.userId(), 20, "管理员被举报测试商品");
        MvcResult againstAdminResult = mockMvc.perform(postJson("/api/v1/reports",
                        reportJson("ITEM", adminItem, "OTHER", "举报管理员自己发布的测试商品。"), fetchCsrf())
                        .session(reporter.session()))
                .andExpect(status().isCreated())
                .andReturn();
        long againstAdminReportId = dataId(againstAdminResult);
        mockMvc.perform(postJson("/api/v1/admin/reports/" + againstAdminReportId + "/review",
                        reportReviewJson("UPHELD", "管理员不应审核自己相关的举报。"), fetchCsrf())
                        .session(admin.session()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("不能处理与自己相关的举报"));
        assertEquals(ReportStatus.PENDING, reportMapper.selectById(againstAdminReportId).getStatus());

        // 管理员作为举报人时同样必须回避。
        long thirdItem = createOnSaleItem(seller.userId(), 25, "管理员作为举报人的测试商品");
        MvcResult adminReportResult = mockMvc.perform(postJson("/api/v1/reports",
                        reportJson("ITEM", thirdItem, "OTHER", "管理员本人提交用于自审拦截的举报。"), fetchCsrf())
                        .session(admin.session()))
                .andExpect(status().isCreated())
                .andReturn();
        long adminReportId = dataId(adminReportResult);
        mockMvc.perform(postJson("/api/v1/admin/reports/" + adminReportId + "/review",
                        reportReviewJson("DISMISSED", "管理员不应审核自己提交的举报。"), fetchCsrf())
                        .session(admin.session()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("不能处理与自己相关的举报"));
        assertEquals(ReportStatus.PENDING, reportMapper.selectById(adminReportId).getStatus());
    }

    @Test
    void notificationsArePrivateAndTrackReadState() throws Exception {
        SessionInfo seller = registerUser("通知卖家");
        SessionInfo buyer = registerUser("通知买家");
        SessionInfo outsider = registerUser("通知路人");
        grantDemoSettlement(buyer.userId(), 200L);
        long itemId = createOnSaleItem(seller.userId(), 120, "通知测试商品");
        long orderId = createCompletedOrder(buyer, seller, itemId);

        MvcResult buyerList = mockMvc.perform(get("/api/v1/notifications").session(buyer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items[0].type").value("ORDER_COMPLETED"))
                .andExpect(jsonPath("$.data.items[0].title").value("订单已完成"))
                .andExpect(jsonPath("$.data.items[0].link").value("/orders?id=" + orderId))
                .andExpect(jsonPath("$.data.items[0].readAt").doesNotExist())
                .andExpect(jsonPath("$.data.items[1].type").value("ORDER_DELIVERED"))
                .andExpect(jsonPath("$.data.items[1].link").value("/orders?id=" + orderId))
                .andReturn();
        String buyerListBody = buyerList.getResponse().getContentAsString(StandardCharsets.UTF_8);
        long firstNotificationId = ((Number) JsonPath.read(buyerListBody, "$.data.items[0].id")).longValue();

        mockMvc.perform(get("/api/v1/notifications").session(seller.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items[0].type").value("ORDER_COMPLETED"))
                .andExpect(jsonPath("$.data.items[1].type").value("ORDER_PAID"));
        mockMvc.perform(get("/api/v1/notifications").session(outsider.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
        mockMvc.perform(get("/api/v1/notifications"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/notifications/unread-count").session(buyer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(2));
        mockMvc.perform(get("/api/v1/notifications/unread-count").session(seller.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(2));

        mockMvc.perform(postWithCsrf("/api/v1/notifications/" + firstNotificationId + "/read", fetchCsrf())
                        .session(outsider.session()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("通知不存在"));
        mockMvc.perform(get("/api/v1/notifications/unread-count").session(buyer.session()))
                .andExpect(jsonPath("$.data.count").value(2));

        mockMvc.perform(postWithCsrf("/api/v1/notifications/" + firstNotificationId + "/read", fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(firstNotificationId))
                .andExpect(jsonPath("$.data.readAt").exists());
        mockMvc.perform(get("/api/v1/notifications/unread-count").session(buyer.session()))
                .andExpect(jsonPath("$.data.count").value(1));
        mockMvc.perform(get("/api/v1/notifications").param("unreadOnly", "true").session(buyer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].type").value("ORDER_DELIVERED"));
        mockMvc.perform(postWithCsrf("/api/v1/notifications/" + firstNotificationId + "/read", fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/notifications/unread-count").session(buyer.session()))
                .andExpect(jsonPath("$.data.count").value(1));

        mockMvc.perform(postWithCsrf("/api/v1/notifications/read-all", fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.updated").value(1));
        mockMvc.perform(get("/api/v1/notifications/unread-count").session(buyer.session()))
                .andExpect(jsonPath("$.data.count").value(0));
        mockMvc.perform(get("/api/v1/notifications").param("unreadOnly", "true").session(buyer.session()))
                .andExpect(jsonPath("$.data.total").value(0));
        mockMvc.perform(get("/api/v1/notifications").session(buyer.session()))
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items[0].readAt").exists())
                .andExpect(jsonPath("$.data.items[1].readAt").exists());
        mockMvc.perform(postWithCsrf("/api/v1/notifications/read-all", fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.updated").value(0));

        // 模拟充值审核结果也会通过通知中心告知申请人。
        SessionInfo applicant = registerUser("充值通知用户");
        MvcResult recharge = mockMvc.perform(postJson("/api/v1/points/recharges",
                        amountRequestJson(100), fetchCsrf()).session(applicant.session()))
                .andExpect(status().isCreated())
                .andReturn();
        long rechargeId = dataId(recharge);
        SessionInfo admin = adminLogin();
        mockMvc.perform(postJson("/api/v1/admin/points/recharges/" + rechargeId + "/review",
                        "{\"decision\":\"APPROVE\"}", fetchCsrf()).session(admin.session()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/notifications").session(applicant.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].type").value("RECHARGE_APPROVED"))
                .andExpect(jsonPath("$.data.items[0].title").value("模拟充值申请已通过"))
                .andExpect(jsonPath("$.data.items[0].link").value("/points"));

        MvcResult rejectedRecharge = mockMvc.perform(postJson("/api/v1/points/recharges",
                        amountRequestJson(20), fetchCsrf()).session(applicant.session()))
                .andExpect(status().isCreated())
                .andReturn();
        long rejectedId = dataId(rejectedRecharge);
        mockMvc.perform(postJson("/api/v1/admin/points/recharges/" + rejectedId + "/review",
                        "{\"decision\":\"REJECT\",\"reason\":\"演示：不符合模拟充值规则\"}", fetchCsrf())
                        .session(admin.session()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/notifications").session(applicant.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items[0].type").value("RECHARGE_REJECTED"))
                .andExpect(jsonPath("$.data.items[0].title").value("模拟充值申请被驳回"))
                .andExpect(jsonPath("$.data.items[0].content").value(containsString("不符合模拟充值规则")));
        assertLedgerBalanced();
    }

    @Test
    void adminStatsRequiresAdminAndTracksActivityDeltas() throws Exception {
        SessionInfo admin = adminLogin();
        MvcResult beforeResult = mockMvc.perform(get("/api/v1/admin/stats").session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn();
        String before = beforeResult.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals(7, ((Number) JsonPath.read(before, "$.data.trend.length()")).intValue());

        long userTotal = readLong(before, "$.data.userTotal");
        long activeUsers = readLong(before, "$.data.activeUsers");
        long newUsers7d = readLong(before, "$.data.newUsers7d");
        long itemTotal = readLong(before, "$.data.itemTotal");
        long onSaleItems = readLong(before, "$.data.onSaleItems");
        long newItems7d = readLong(before, "$.data.newItems7d");
        long todayNewUsers = readLong(before, "$.data.trend[6].newUsers");
        long todayNewItems = readLong(before, "$.data.trend[6].newItems");
        assertEquals(readLong(before, "$.data.refundingOrders"), readLong(before, "$.data.pendingRefunds"));

        SessionInfo newUser = registerUser("统计新增用户");
        long itemId = createOnSaleItem(newUser.userId(), 25, "统计新增商品");
        assertNotNull(itemMapper.selectById(itemId));

        MvcResult afterResult = mockMvc.perform(get("/api/v1/admin/stats").session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.trend.length()").value(7))
                .andExpect(jsonPath("$.data.pendingRefunds").value(readLong(before, "$.data.refundingOrders")))
                .andReturn();
        String after = afterResult.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals(userTotal + 1, readLong(after, "$.data.userTotal"));
        assertEquals(activeUsers + 1, readLong(after, "$.data.activeUsers"));
        assertEquals(newUsers7d + 1, readLong(after, "$.data.newUsers7d"));
        assertEquals(itemTotal + 1, readLong(after, "$.data.itemTotal"));
        assertEquals(onSaleItems + 1, readLong(after, "$.data.onSaleItems"));
        assertEquals(newItems7d + 1, readLong(after, "$.data.newItems7d"));
        assertEquals(todayNewUsers + 1, readLong(after, "$.data.trend[6].newUsers"));
        assertEquals(todayNewItems + 1, readLong(after, "$.data.trend[6].newItems"));

        mockMvc.perform(get("/api/v1/admin/stats").session(newUser.session()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/stats"))
                .andExpect(status().isUnauthorized());
        assertLedgerBalanced();
    }

    private long createOrder(SessionInfo buyer, long itemId) throws Exception {
        MvcResult created = mockMvc.perform(postJson("/api/v1/orders", orderJson(itemId), fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isCreated())
                .andReturn();
        return dataId(created);
    }

    private long createPaidOrder(SessionInfo buyer, long itemId) throws Exception {
        long orderId = createOrder(buyer, itemId);
        mockMvc.perform(postWithCsrf("/api/v1/orders/" + orderId + "/pay", fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAID"));
        return orderId;
    }

    private long createCompletedOrder(SessionInfo buyer, SessionInfo seller, long itemId) throws Exception {
        long orderId = createPaidOrder(buyer, itemId);
        mockMvc.perform(postWithCsrf("/api/v1/orders/" + orderId + "/deliver", fetchCsrf())
                        .session(seller.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DELIVERED"));
        mockMvc.perform(postWithCsrf("/api/v1/orders/" + orderId + "/confirm", fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));
        return orderId;
    }

    private long createOnSaleItem(long sellerId, int pricePoints, String titleHint) {
        Item item = new Item();
        item.setSellerId(sellerId);
        item.setCategoryId(categoryMapper.selectList(null).get(0).getId());
        item.setTitle(titleHint + "-" + randomToken());
        item.setDescription("阶段五集成测试用商品，不代表真实交易。");
        item.setPricePoints(pricePoints);
        item.setConditionLevel(ItemCondition.GOOD);
        item.setCampusLocation("测试交易地点");
        item.setStatus(ItemStatus.ON_SALE);
        LocalDateTime now = LocalDateTime.now();
        item.setCreatedAt(now);
        item.setUpdatedAt(now);
        itemMapper.insert(item);
        return item.getId();
    }

    private List<CreditScoreLog> creditLogsFor(long userId) {
        return creditScoreLogMapper.selectList(Wrappers.<CreditScoreLog>lambdaQuery()
                .eq(CreditScoreLog::getUserId, userId)
                .orderByAsc(CreditScoreLog::getId));
    }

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

    private void assertLedgerBalanced() {
        List<PointsLedgerEntry> entries = pointsLedgerEntryMapper.selectList(null);
        long entryTotal = entries.stream().mapToLong(entry -> entry.getAmount() == null ? 0L : entry.getAmount()).sum();
        assertEquals(0L, entryTotal, "全部分录金额之和必须为 0");

        var sumByAccount = entries.stream().collect(java.util.stream.Collectors.groupingBy(
                PointsLedgerEntry::getAccountId,
                java.util.stream.Collectors.summingLong(entry -> entry.getAmount() == null ? 0L : entry.getAmount())));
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

    private MockHttpServletRequestBuilder postWithCsrf(String path, Csrf csrf) {
        return post(path)
                .cookie(csrf.cookie())
                .header("X-XSRF-TOKEN", csrf.token());
    }

    private long dataId(MvcResult result) throws Exception {
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        return ((Number) JsonPath.read(body, "$.data.id")).longValue();
    }

    private long readLong(String json, String path) {
        return ((Number) JsonPath.read(json, path)).longValue();
    }

    private String orderJson(long itemId) {
        return "{\"itemId\":%d}".formatted(itemId);
    }

    private String reviewRequestJson(int rating, String content) {
        if (content == null) {
            return "{\"rating\":%d}".formatted(rating);
        }
        return "{\"rating\":%d,\"content\":\"%s\"}".formatted(rating, content);
    }

    private String reportJson(String targetType, long targetId, String reason, String description) {
        return "{\"targetType\":\"%s\",\"targetId\":%d,\"reason\":\"%s\",\"description\":\"%s\"}"
                .formatted(targetType, targetId, reason, description);
    }

    private String reportReviewJson(String decision, String note) {
        if (note == null) {
            return "{\"decision\":\"%s\"}".formatted(decision);
        }
        return "{\"decision\":\"%s\",\"note\":\"%s\"}".formatted(decision, note);
    }

    private String amountRequestJson(int amount) {
        return "{\"amount\":%d,\"clientRequestId\":\"stage5-%s\"}".formatted(amount, randomToken());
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
        return "stage5-" + randomToken() + "@example.edu.cn";
    }

    private String randomToken() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }

    private record Csrf(String token, Cookie cookie) {
    }

    private record SessionInfo(MockHttpSession session, long userId, String email) {
    }
}
