package com.campusmarket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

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

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campusmarket.common.BizException;
import com.campusmarket.domain.AdminAuditLog;
import com.campusmarket.domain.Item;
import com.campusmarket.domain.ItemCondition;
import com.campusmarket.domain.ItemStatus;
import com.campusmarket.domain.Order;
import com.campusmarket.domain.OrderStatus;
import com.campusmarket.domain.OrderStatusLog;
import com.campusmarket.domain.PointsAccount;
import com.campusmarket.domain.PointsBucket;
import com.campusmarket.domain.PointsLedgerEntry;
import com.campusmarket.domain.PointsOwnerType;
import com.campusmarket.domain.PointsRequestStatus;
import com.campusmarket.domain.PointsTransactionType;
import com.campusmarket.domain.ReviewDecision;
import com.campusmarket.domain.User;
import com.campusmarket.domain.WithdrawRequest;
import com.campusmarket.dto.OrderDtos.CreateOrderRequest;
import com.campusmarket.dto.OrderDtos.RefundRequest;
import com.campusmarket.dto.OrderDtos.RefundReviewRequest;
import com.campusmarket.dto.PointsDtos.AmountRequest;
import com.campusmarket.dto.PointsDtos.ReviewRequest;
import com.campusmarket.mapper.AdminAuditLogMapper;
import com.campusmarket.mapper.CategoryMapper;
import com.campusmarket.mapper.ItemMapper;
import com.campusmarket.mapper.OrderMapper;
import com.campusmarket.mapper.OrderStatusLogMapper;
import com.campusmarket.mapper.PointsAccountMapper;
import com.campusmarket.mapper.PointsLedgerEntryMapper;
import com.campusmarket.mapper.UserMapper;
import com.campusmarket.mapper.WithdrawRequestMapper;
import com.campusmarket.service.AdminPointsService;
import com.campusmarket.service.ItemService;
import com.campusmarket.service.OrderService;
import com.campusmarket.service.PointsLedgerService;
import com.campusmarket.service.PointsService;
import com.jayway.jsonpath.JsonPath;

import jakarta.servlet.http.Cookie;

/**
 * 阶段四端到端测试：下单、积分托管支付、交付确认、退款、权限与自动维护任务。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StageFourIntegrationTest {

    private static final String PASSWORD = "Test@12345";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OrderMapper orderMapper;

    @Autowired
    private OrderStatusLogMapper orderStatusLogMapper;

    @Autowired
    private ItemMapper itemMapper;

    @Autowired
    private CategoryMapper categoryMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private PointsAccountMapper pointsAccountMapper;

    @Autowired
    private PointsLedgerEntryMapper pointsLedgerEntryMapper;

    @Autowired
    private PointsLedgerService pointsLedgerService;

    @Autowired
    private AdminAuditLogMapper adminAuditLogMapper;

    @Autowired
    private ItemService itemService;

    @Autowired
    private OrderService orderService;

    @Autowired
    private PointsService points;

    @Autowired
    private AdminPointsService adminPoints;

    @Autowired
    private WithdrawRequestMapper withdrawals;

    @Test
    void rechargingAfterSpendingSalesCannotRestoreWithdrawalQuota() throws Exception {
        SessionInfo buyer = registerUser("消费后充值");
        SessionInfo seller = registerUser("销售结算");
        grantDemoSettlement(buyer.userId(), 200);
        long id = createPaidOrder(buyer, createOnSaleItem(seller.userId(), 200, "二手课本"));
        orderService.deliver(seller.userId(), id);
        orderService.confirm(buyer.userId(), id);
        assertEquals(200, points.summary(seller.userId()).withdrawable());
        recharge(buyer, 100);

        mockMvc.perform(get("/api/v1/points/me").session(buyer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.available").value(100))
                .andExpect(jsonPath("$.data.settledIncome").value(200))
                .andExpect(jsonPath("$.data.withdrawable").value(0));
        mockMvc.perform(postJson("/api/v1/points/withdrawals", "{\"amount\":1}", fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isBadRequest());
        assertEquals(0, points.summary(buyer.userId()).frozen());
        assertEquals(0, points.listWithdrawals(buyer.userId(), 1, 10).total());
        assertLedgerBalanced();
    }

    @Test
    void mixedPaymentsRestoreOnlyTheirOwnSalesPortionOnRefund() throws Exception {
        SessionInfo buyer = registerUser("混合支付");
        SessionInfo seller = registerUser("退款卖家");
        long userId = buyer.userId();
        grantDemoSettlement(userId, 200);
        recharge(buyer, 100);
        long mixed = createPaidOrder(buyer, createOnSaleItem(seller.userId(), 150, "混合支付商品"));
        assertEquals(150, points.summary(userId).withdrawable());
        recharge(buyer, 80);
        long prepaid = createPaidOrder(buyer, createOnSaleItem(seller.userId(), 40, "充值积分商品"));
        assertEquals(150, points.summary(userId).withdrawable());
        var hold = points.createWithdrawal(userId, new AmountRequest(30L, randomToken()));
        refund(buyer, seller, prepaid);
        assertEquals(120, points.summary(userId).withdrawable());
        refund(buyer, seller, mixed);
        assertEquals(170, points.summary(userId).withdrawable());
        adminPoints.reviewWithdrawal(adminLogin().userId(), hold.id(), new ReviewRequest(ReviewDecision.REJECT, "驳回解冻"));
        var summary = points.summary(userId);
        assertEquals(380, summary.available());
        assertEquals(200, summary.withdrawable());
        assertEquals(200, summary.settledIncome());
        var payout = points.createWithdrawal(userId, new AmountRequest(200L, randomToken()));
        adminPoints.reviewWithdrawal(adminLogin().userId(), payout.id(), new ReviewRequest(ReviewDecision.APPROVE, null));
        assertEquals(180, points.summary(userId).available());
        assertEquals(0, points.summary(userId).withdrawable());
        assertLedgerBalanced();
    }

    @Test
    void concurrentPaymentAndWithdrawalCannotUseTheSameSalesTwice() throws Exception {
        SessionInfo buyer = registerUser("并发积分");
        SessionInfo seller = registerUser("并发卖家");
        grantDemoSettlement(buyer.userId(), 100);
        long item = createOnSaleItem(seller.userId(), 100, "并发商品");
        long order = orderService.create(buyer.userId(), new CreateOrderRequest(item)).id();
        var barrier = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var payment = pool.submit(() -> {
                barrier.await(5, TimeUnit.SECONDS);
                try {
                    orderService.pay(buyer.userId(), order);
                    return true;
                } catch (BizException e) {
                    assertEquals(HttpStatus.CONFLICT, e.getStatus());
                    return false;
                }
            });
            var withdrawal = pool.submit(() -> {
                barrier.await(5, TimeUnit.SECONDS);
                try {
                    points.createWithdrawal(buyer.userId(), new AmountRequest(100L, randomToken()));
                    return true;
                } catch (BizException e) {
                    assertEquals(HttpStatus.BAD_REQUEST, e.getStatus());
                    return false;
                }
            });
            boolean paid = payment.get(10, TimeUnit.SECONDS);
            assertEquals(!paid, withdrawal.get(10, TimeUnit.SECONDS));
            assertEquals(paid ? OrderStatus.PAID : OrderStatus.CREATED, orderMapper.selectById(order).getStatus());
            assertEquals(paid ? 0 : 100, points.summary(buyer.userId()).frozen());
        }
        recharge(buyer, 100);
        assertEquals(0, points.summary(buyer.userId()).withdrawable());
        assertLedgerBalanced();
    }

    @Test
    void legacyFreezeWithInsufficientSalesCanOnlyBeRejected() throws Exception {
        SessionInfo buyer = registerUser("旧版冻结");
        SessionInfo seller = registerUser("旧版卖家");
        long admin = adminLogin().userId();
        long uid = buyer.userId();
        grantDemoSettlement(uid, 100);
        createPaidOrder(buyer, createOnSaleItem(seller.userId(), 100, "旧版订单"));
        recharge(buyer, 60);
        // 旧版本可能在销售所得全部花完后，仍允许冻结后来充值的积分。
        var legacy = new WithdrawRequest();
        legacy.setUserId(uid);
        legacy.setAmount(60L);
        legacy.setStatus(PointsRequestStatus.PENDING);
        legacy.setCreatedAt(LocalDateTime.now());
        withdrawals.insert(legacy);
        pointsLedgerService.post("WITHDRAW_REQUEST:" + legacy.getId() + ":FREEZE",
                PointsTransactionType.WITHDRAW_FREEZE, 60, "WITHDRAW_REQUEST", legacy.getId(), "旧版冻结",
                List.of(new PointsLedgerService.Posting(PointsOwnerType.USER, uid, PointsBucket.AVAILABLE, -60),
                        new PointsLedgerService.Posting(PointsOwnerType.USER, uid, PointsBucket.FROZEN, 60)));
        BizException denied = assertThrows(BizException.class, () -> adminPoints.reviewWithdrawal(
                admin, legacy.getId(), new ReviewRequest(ReviewDecision.APPROVE, null)));
        assertEquals(HttpStatus.CONFLICT, denied.getStatus());
        assertEquals(60, points.summary(uid).frozen());
        adminPoints.reviewWithdrawal(admin, legacy.getId(), new ReviewRequest(ReviewDecision.REJECT, "旧版额度不符"));
        assertEquals(60, points.summary(uid).available());
        assertEquals(0, points.summary(uid).withdrawable());
        assertLedgerBalanced();
    }

    private void recharge(SessionInfo buyer, long amount) throws Exception {
        var request = points.createRecharge(buyer.userId(), new AmountRequest(amount, randomToken()));
        adminPoints.reviewRecharge(adminLogin().userId(), request.id(), new ReviewRequest(ReviewDecision.APPROVE, null));
    }

    private void refund(SessionInfo buyer, SessionInfo seller, long orderId) {
        orderService.requestRefund(buyer.userId(), orderId, new RefundRequest("测试原路退回"));
        orderService.reviewRefundBySeller(seller.userId(), orderId, new RefundReviewRequest(ReviewDecision.APPROVE, null));
    }

    @Test
    void orderLifecycleMovesPointsThroughEscrowAndUpdatesItemState() throws Exception {
        SessionInfo seller = registerUser("订单卖家甲");
        SessionInfo buyer = registerUser("订单买家甲");
        setContact(seller, "seller_wx", "10001", "13900000001");
        setContact(buyer, "buyer_wx", "10002", "13900000002");
        grantDemoSettlement(buyer.userId(), 500L);
        long itemId = createOnSaleItem(seller.userId(), 300, "机械键盘订单测试");
        SessionInfo admin = adminLogin();

        MvcResult created = mockMvc.perform(postJson("/api/v1/orders", orderJson(itemId), fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("CREATED"))
                .andExpect(jsonPath("$.data.amount").value(300))
                .andExpect(jsonPath("$.data.buyerContact").doesNotExist())
                .andReturn();
        long orderId = dataId(created);
        String orderNo = JsonPath.read(
                created.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.data.orderNo");
        assertEquals(ItemStatus.RESERVED, itemMapper.selectById(itemId).getStatus());

        // 一个商品只能有一个有效订单；不能购买自己的商品。
        mockMvc.perform(postJson("/api/v1/orders", orderJson(itemId), fetchCsrf()).session(buyer.session()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("商品当前不可购买"));
        long sellerItem = createOnSaleItem(seller.userId(), 99, "自购禁测商品");
        mockMvc.perform(postJson("/api/v1/orders", orderJson(sellerItem), fetchCsrf()).session(seller.session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("不能购买自己发布的商品"));

        BizException updateGuard = assertThrows(BizException.class,
                () -> itemService.update(seller.userId(), itemId, null));
        assertEquals(HttpStatus.CONFLICT, updateGuard.getStatus());
        assertEquals("交易中或已售出的商品不能编辑", updateGuard.getMessage());
        mockMvc.perform(deleteWithCsrf("/api/v1/items/" + itemId, fetchCsrf()).session(seller.session()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("交易中或已售出的商品不能删除"));

        mockMvc.perform(get("/api/v1/orders/{id}", orderId).session(buyer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CREATED"))
                .andExpect(jsonPath("$.data.buyerContact").doesNotExist())
                .andExpect(jsonPath("$.data.sellerContact").doesNotExist())
                .andExpect(jsonPath("$.data.logs[0].action").value("CREATE"));
        mockMvc.perform(get("/api/v1/orders").param("role", "buyer").session(buyer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(orderId));
        mockMvc.perform(get("/api/v1/orders").param("role", "seller").session(seller.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1));
        mockMvc.perform(get("/api/v1/admin/orders").param("keyword", orderNo).session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1));

        mockMvc.perform(postWithCsrf("/api/v1/orders/" + orderId + "/pay", fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAID"))
                .andExpect(jsonPath("$.data.buyerContact.wechat").value("buyer_wx"))
                .andExpect(jsonPath("$.data.sellerContact.wechat").value("seller_wx"));
        assertEquals(200L, balanceOf(buyer.userId(), PointsBucket.AVAILABLE));
        assertEquals(0L, balanceOf(seller.userId(), PointsBucket.AVAILABLE));

        mockMvc.perform(postWithCsrf("/api/v1/orders/" + orderId + "/deliver", fetchCsrf())
                        .session(seller.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DELIVERED"));
        mockMvc.perform(postWithCsrf("/api/v1/orders/" + orderId + "/deliver", fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("无权操作该订单"));
        mockMvc.perform(postWithCsrf("/api/v1/orders/" + orderId + "/confirm", fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));
        assertEquals(ItemStatus.SOLD, itemMapper.selectById(itemId).getStatus());
        assertEquals(200L, balanceOf(buyer.userId(), PointsBucket.AVAILABLE));
        assertEquals(300L, balanceOf(seller.userId(), PointsBucket.AVAILABLE));

        // 清空后从数据库重新读取，已完成订单也不能再展示旧联系方式。
        Csrf csrf = fetchCsrf();
        mockMvc.perform(put("/api/v1/users/me/contact").session(buyer.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"wechat":"  ","qq":null,"phone":""}
                                """)
                        .cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/auth/me").session(buyer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.contactWechat").doesNotExist())
                .andExpect(jsonPath("$.data.contactQq").doesNotExist())
                .andExpect(jsonPath("$.data.contactPhone").doesNotExist());
        mockMvc.perform(get("/api/v1/orders/{id}", orderId).session(seller.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.buyerContact").doesNotExist())
                .andExpect(jsonPath("$.data.sellerContact.wechat").value("seller_wx"));

        // 管理员能看到订单，但不应通过管理员列表拿到交易双方的联系方式。
        mockMvc.perform(get("/api/v1/admin/orders").param("keyword", orderNo).session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].buyerContact").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].sellerContact").doesNotExist());
        mockMvc.perform(postWithCsrf("/api/v1/orders/" + orderId + "/pay", fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isConflict());

        List<String> actions = orderStatusLogMapper.selectList(Wrappers.<OrderStatusLog>lambdaQuery()
                        .eq(OrderStatusLog::getOrderId, orderId)
                        .orderByAsc(OrderStatusLog::getId))
                .stream().map(OrderStatusLog::getAction).toList();
        assertEquals(List.of("CREATE", "PAY", "DELIVER", "CONFIRM"), actions);
        assertLedgerBalanced();
    }

    @Test
    void sellerRefundReviewRestoresStateAndRejectsWithoutReason() throws Exception {
        SessionInfo seller = registerUser("退款卖家");
        SessionInfo buyer = registerUser("退款买家");
        grantDemoSettlement(buyer.userId(), 500L);
        long itemId = createOnSaleItem(seller.userId(), 120, "退款测试商品");
        long orderId = createPaidOrder(buyer, itemId);
        assertEquals(380L, balanceOf(buyer.userId(), PointsBucket.AVAILABLE));
        assertEquals(ItemStatus.RESERVED, itemMapper.selectById(itemId).getStatus());

        mockMvc.perform(postJson("/api/v1/orders/" + orderId + "/refund-request",
                        refundJson("   "), fetchCsrf()).session(buyer.session()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(postJson("/api/v1/orders/" + orderId + "/refund-request",
                        refundJson("商品有划痕"), fetchCsrf()).session(buyer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REFUNDING"));

        mockMvc.perform(postJson("/api/v1/orders/" + orderId + "/refund-review",
                        reviewJson("REJECT", null), fetchCsrf()).session(seller.session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("驳回退款申请时必须填写原因"));
        mockMvc.perform(postJson("/api/v1/orders/" + orderId + "/refund-review",
                        reviewJson("REJECT", "商品与描述一致"), fetchCsrf()).session(seller.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAID"))
                .andExpect(jsonPath("$.data.refundReviewNote").value("商品与描述一致"));
        mockMvc.perform(postJson("/api/v1/orders/" + orderId + "/refund-review",
                        reviewJson("APPROVE", ""), fetchCsrf()).session(buyer.session()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("无权操作该订单"));

        mockMvc.perform(postJson("/api/v1/orders/" + orderId + "/refund-request",
                        refundJson("商品有划痕"), fetchCsrf()).session(buyer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REFUNDING"));
        mockMvc.perform(postJson("/api/v1/orders/" + orderId + "/refund-review",
                        reviewJson("APPROVE", ""), fetchCsrf()).session(seller.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REFUNDED"));
        assertEquals(ItemStatus.ON_SALE, itemMapper.selectById(itemId).getStatus());
        assertEquals(500L, balanceOf(buyer.userId(), PointsBucket.AVAILABLE));
        assertEquals(0L, balanceOf(seller.userId(), PointsBucket.AVAILABLE));
        mockMvc.perform(get("/api/v1/orders/{id}", orderId).session(buyer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.buyerContact").doesNotExist())
                .andExpect(jsonPath("$.data.refundReason").value("商品有划痕"));
        assertLedgerBalanced();
    }

    @Test
    void adminRefundReviewCannotAuditOwnTradeAndWritesAuditLog() throws Exception {
        SessionInfo seller = registerUser("管理员退款卖家");
        SessionInfo buyer = registerUser("管理员退款买家");
        grantDemoSettlement(buyer.userId(), 500L);
        long itemId = createOnSaleItem(seller.userId(), 100, "管理员退款测试");
        long orderId = createPaidOrder(buyer, itemId);
        mockMvc.perform(postWithCsrf("/api/v1/orders/" + orderId + "/deliver", fetchCsrf())
                        .session(seller.session()))
                .andExpect(status().isOk());
        mockMvc.perform(postJson("/api/v1/orders/" + orderId + "/refund-request",
                        refundJson("不需要了"), fetchCsrf()).session(buyer.session()))
                .andExpect(status().isOk());

        SessionInfo admin = adminLogin();
        mockMvc.perform(get("/api/v1/admin/orders").param("keyword",
                        orderMapper.selectById(orderId).getOrderNo()).session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].buyerContact").doesNotExist());
        mockMvc.perform(postJson("/api/v1/admin/orders/" + orderId + "/refund-review",
                        reviewJson("APPROVE", "管理员同意退款"), fetchCsrf()).session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REFUNDED"))
                .andExpect(jsonPath("$.data.refundReviewNote").value("管理员同意退款"));
        assertEquals(ItemStatus.ON_SALE, itemMapper.selectById(itemId).getStatus());
        assertEquals(500L, balanceOf(buyer.userId(), PointsBucket.AVAILABLE));
        assertEquals(0L, balanceOf(seller.userId(), PointsBucket.AVAILABLE));
        long audits = adminAuditLogMapper.selectCount(Wrappers.<AdminAuditLog>lambdaQuery()
                .eq(AdminAuditLog::getAdminId, admin.userId())
                .eq(AdminAuditLog::getActionType, "ORDER_REFUND_REVIEW")
                .eq(AdminAuditLog::getTargetType, "ORDER")
                .eq(AdminAuditLog::getTargetId, orderId));
        assertEquals(1L, audits);

        // 管理员作为卖家时，不能通过管理员审核接口处理自己参与交易的退款。
        SessionInfo buyer2 = registerUser("管理员订单买家");
        grantDemoSettlement(buyer2.userId(), 100L);
        long adminItem = createOnSaleItem(admin.userId(), 50, "管理员自己在售商品");
        long selfOrderId = createPaidOrder(buyer2, adminItem);
        mockMvc.perform(postJson("/api/v1/orders/" + selfOrderId + "/refund-request",
                        refundJson("想退款"), fetchCsrf()).session(buyer2.session()))
                .andExpect(status().isOk());
        mockMvc.perform(postJson("/api/v1/admin/orders/" + selfOrderId + "/refund-review",
                        reviewJson("APPROVE", ""), fetchCsrf()).session(admin.session()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("不能审核自己参与交易的订单"));
        assertEquals(OrderStatus.REFUNDING, orderMapper.selectById(selfOrderId).getStatus());
        assertLedgerBalanced();
    }

    @Test
    void permissionsStateGuardsAndInsufficientBalanceAreEnforced() throws Exception {
        SessionInfo seller = registerUser("权限卖家");
        SessionInfo buyer = registerUser("权限买家");
        SessionInfo outsider = registerUser("权限路人");
        long itemId = createOnSaleItem(seller.userId(), 60, "权限测试商品");

        mockMvc.perform(postJson("/api/v1/orders", orderJson(itemId), fetchCsrf()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON)
                        .content(orderJson(itemId)).session(buyer.session()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/orders").session(buyer.session()))
                .andExpect(status().isForbidden());

        MvcResult created = mockMvc.perform(postJson("/api/v1/orders", orderJson(itemId), fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isCreated()).andReturn();
        long orderId = dataId(created);
        mockMvc.perform(get("/api/v1/orders/{id}", orderId).session(outsider.session()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("无权查看该订单"));
        mockMvc.perform(postWithCsrf("/api/v1/orders/" + orderId + "/pay", fetchCsrf())
                        .session(outsider.session()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("无权操作该订单"));
        mockMvc.perform(postWithCsrf("/api/v1/orders/" + orderId + "/deliver", fetchCsrf())
                        .session(seller.session()))
                .andExpect(status().isConflict());
        mockMvc.perform(postWithCsrf("/api/v1/orders/" + orderId + "/pay", fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("积分账户余额不足"));
        assertEquals(OrderStatus.CREATED, orderMapper.selectById(orderId).getStatus());
        assertEquals(ItemStatus.RESERVED, itemMapper.selectById(itemId).getStatus());

        mockMvc.perform(postWithCsrf("/api/v1/orders/" + orderId + "/cancel", fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
        assertEquals(ItemStatus.ON_SALE, itemMapper.selectById(itemId).getStatus());
        mockMvc.perform(postWithCsrf("/api/v1/orders/" + orderId + "/cancel", fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("只有待支付订单可以取消"));
        mockMvc.perform(postWithCsrf("/api/v1/orders/" + orderId + "/pay", fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("当前订单状态不可支付"));
        mockMvc.perform(get("/api/v1/orders/99999999").session(buyer.session()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("订单不存在"));
        mockMvc.perform(get("/api/v1/orders").param("role", "stranger").session(buyer.session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("订单角色只能是 buyer 或 seller"));
        assertLedgerBalanced();
    }

    @Test
    void maintenanceCancelsExpiredUnpaidOrdersAndAutoConfirmsDeliveredOrders() throws Exception {
        SessionInfo seller = registerUser("超时卖家");
        SessionInfo buyer = registerUser("超时买家");
        grantDemoSettlement(buyer.userId(), 500L);
        long item1 = createOnSaleItem(seller.userId(), 100, "超时未支付商品");
        MvcResult created = mockMvc.perform(postJson("/api/v1/orders", orderJson(item1), fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isCreated()).andReturn();
        long unpaidId = dataId(created);
        orderMapper.update(null, Wrappers.<Order>lambdaUpdate()
                .eq(Order::getId, unpaidId)
                .set(Order::getCreatedAt, LocalDateTime.now().minusMinutes(20)));
        mockMvc.perform(postWithCsrf("/api/v1/orders/" + unpaidId + "/pay", fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("订单已超时，请重新下单"));
        orderService.expireUnpaidOrders();
        assertEquals(OrderStatus.CANCELLED, orderMapper.selectById(unpaidId).getStatus());
        assertEquals(ItemStatus.ON_SALE, itemMapper.selectById(item1).getStatus());
        OrderStatusLog timeoutLog = lastLog(unpaidId);
        assertEquals("TIMEOUT_CANCEL", timeoutLog.getAction());
        assertNull(timeoutLog.getOperatorId());

        long item2 = createOnSaleItem(seller.userId(), 150, "自动确认商品");
        long deliveredOrderId = createPaidOrder(buyer, item2);
        mockMvc.perform(postWithCsrf("/api/v1/orders/" + deliveredOrderId + "/deliver", fetchCsrf())
                        .session(seller.session()))
                .andExpect(status().isOk());
        orderMapper.update(null, Wrappers.<Order>lambdaUpdate()
                .eq(Order::getId, deliveredOrderId)
                .set(Order::getDeliveredAt, LocalDateTime.now().minusDays(8)));
        orderService.autoConfirmDeliveredOrders();
        assertEquals(OrderStatus.COMPLETED, orderMapper.selectById(deliveredOrderId).getStatus());
        assertEquals(ItemStatus.SOLD, itemMapper.selectById(item2).getStatus());
        assertEquals(350L, balanceOf(buyer.userId(), PointsBucket.AVAILABLE));
        assertEquals(150L, balanceOf(seller.userId(), PointsBucket.AVAILABLE));
        assertEquals(150L, points.summary(seller.userId()).withdrawable());
        OrderStatusLog autoLog = lastLog(deliveredOrderId);
        assertEquals("AUTO_CONFIRM", autoLog.getAction());
        assertNull(autoLog.getOperatorId());
        assertLedgerBalanced();
    }

    private long createPaidOrder(SessionInfo buyer, long itemId) throws Exception {
        MvcResult created = mockMvc.perform(postJson("/api/v1/orders", orderJson(itemId), fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isCreated())
                .andReturn();
        long orderId = dataId(created);
        mockMvc.perform(postWithCsrf("/api/v1/orders/" + orderId + "/pay", fetchCsrf())
                        .session(buyer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAID"));
        return orderId;
    }

    private OrderStatusLog lastLog(long orderId) {
        List<OrderStatusLog> logs = orderStatusLogMapper.selectList(Wrappers.<OrderStatusLog>lambdaQuery()
                .eq(OrderStatusLog::getOrderId, orderId)
                .orderByDesc(OrderStatusLog::getId));
        assertTrue(!logs.isEmpty(), "订单应至少有一条状态日志");
        return logs.get(0);
    }

    private long createOnSaleItem(long sellerId, int pricePoints, String titleHint) {
        Item item = new Item();
        item.setSellerId(sellerId);
        item.setCategoryId(categoryMapper.selectList(null).get(0).getId());
        item.setTitle(titleHint + "-" + randomToken());
        item.setDescription("阶段四集成测试用商品，不代表真实交易。");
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

    private void setContact(SessionInfo who, String wechat, String qq, String phone) {
        User user = userMapper.selectById(who.userId());
        user.setContactWechat(wechat);
        user.setContactQq(qq);
        user.setContactPhone(phone);
        userMapper.updateById(user);
    }

    private long balanceOf(long userId, PointsBucket bucket) {
        PointsAccount account = pointsAccountMapper.selectOne(Wrappers.<PointsAccount>lambdaQuery()
                .eq(PointsAccount::getOwnerType, PointsOwnerType.USER)
                .eq(PointsAccount::getOwnerId, userId)
                .eq(PointsAccount::getBucket, bucket));
        return account == null || account.getBalance() == null ? 0L : account.getBalance();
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

    private MockHttpServletRequestBuilder postWithCsrf(String path, Csrf csrf) {
        return post(path)
                .cookie(csrf.cookie())
                .header("X-XSRF-TOKEN", csrf.token());
    }

    private MockHttpServletRequestBuilder deleteWithCsrf(String path, Csrf csrf) {
        return delete(path)
                .cookie(csrf.cookie())
                .header("X-XSRF-TOKEN", csrf.token());
    }

    private long dataId(MvcResult result) throws Exception {
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        return ((Number) JsonPath.read(body, "$.data.id")).longValue();
    }

    private String orderJson(long itemId) {
        return "{\"itemId\":%d}".formatted(itemId);
    }

    private String refundJson(String reason) {
        return "{\"reason\":\"%s\"}".formatted(reason == null ? "" : reason);
    }

    private String reviewJson(String decision, String reason) {
        if (reason == null) {
            return "{\"decision\":\"%s\"}".formatted(decision);
        }
        return "{\"decision\":\"%s\",\"reason\":\"%s\"}".formatted(decision, reason);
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
        return "stage4-" + randomToken() + "@example.edu.cn";
    }

    private String randomToken() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }

    private record Csrf(String token, Cookie cookie) {
    }

    private record SessionInfo(MockHttpSession session, long userId, String email) {
    }
}
