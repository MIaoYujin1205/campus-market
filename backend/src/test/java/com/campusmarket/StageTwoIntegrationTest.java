package com.campusmarket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campusmarket.domain.AdminAuditLog;
import com.campusmarket.mapper.AdminAuditLogMapper;
import com.jayway.jsonpath.JsonPath;

import jakarta.servlet.http.Cookie;

/**
 * 阶段二端到端测试：图片上传、商品发布/审核/编辑/上下架/删除、
 * 公开搜索与卖家隐私、管理员权限和审计日志。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StageTwoIntegrationTest {

    private static final String PASSWORD = "Test@12345";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdminAuditLogMapper adminAuditLogMapper;

    @Test
    void publicCatalogAndAuthBoundariesAreEnforced() throws Exception {
        mockMvc.perform(get("/api/v1/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data[0].name").value("数码电子"))
                .andExpect(jsonPath("$.data[6].name").value("其他"));

        mockMvc.perform(get("/api/v1/items")
                        .param("keyword", "不存在的关键字-" + randomToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));

        mockMvc.perform(get("/api/v1/items/mine"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void itemLifecycleCoversReviewEditRejectOffShelfAndSoftDelete() throws Exception {
        List<Long> categories = categoryIds();
        long categoryId = categories.get(0);
        SessionInfo seller = registerUser("商品卖家");
        SessionInfo admin = adminLogin();

        UploadedImage image = uploadPng(seller);
        mockMvc.perform(get(image.url()))
                .andExpect(status().isOk());

        String title = "生命周期-" + randomToken();
        Csrf createCsrf = fetchCsrf();
        MvcResult created = mockMvc.perform(postJson(
                        "/api/v1/items",
                        itemJson(title, categoryId, 120, List.of(image.id())),
                        createCsrf
                ).session(seller.session()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.seller.nickname").value("商品卖家"))
                .andExpect(jsonPath("$.data.images[0].fileId").value((int) image.id()))
                .andExpect(jsonPath("$.data.images[0].url").isNotEmpty())
                .andReturn();
        long itemId = dataId(created);

        // 未审核商品不能出现在公开列表或公开详情中。
        mockMvc.perform(get("/api/v1/items").param("keyword", title))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
        mockMvc.perform(get("/api/v1/items/" + itemId))
                .andExpect(status().isNotFound());

        // 普通用户不能进入管理端，也不能审核商品。
        mockMvc.perform(get("/api/v1/admin/items").session(seller.session()))
                .andExpect(status().isForbidden());
        mockMvc.perform(postJson(
                        "/api/v1/admin/items/" + itemId + "/review",
                        "{\"decision\":\"APPROVE\"}",
                        fetchCsrf()
                ).session(seller.session()))
                .andExpect(status().isForbidden());

        // 管理端可以看到待审核商品并批准。
        mockMvc.perform(get("/api/v1/admin/items")
                        .param("status", "PENDING")
                        .param("keyword", title)
                        .session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1));

        Csrf approveCsrf = fetchCsrf();
        mockMvc.perform(postJson(
                        "/api/v1/admin/items/" + itemId + "/review",
                        "{\"decision\":\"APPROVE\"}",
                        approveCsrf
                ).session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ON_SALE"))
                .andExpect(jsonPath("$.data.rejectReason").doesNotExist());

        // 公开列表、公开详情可见，且不泄露卖家隐私字段。
        mockMvc.perform(get("/api/v1/items").param("keyword", title))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value((int) itemId))
                .andExpect(jsonPath("$.data.items[0].coverUrl").isNotEmpty());
        mockMvc.perform(get("/api/v1/items/" + itemId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value(title))
                .andExpect(jsonPath("$.data.categoryName").isNotEmpty())
                .andExpect(jsonPath("$.data.seller.email").doesNotExist())
                .andExpect(jsonPath("$.data.seller.contactWechat").doesNotExist())
                .andExpect(jsonPath("$.data.seller.contactPhone").doesNotExist());

        // 卖家编辑后必须重新审核，公开页面立即不可见。
        String changedTitle = title + "-改";
        Csrf updateCsrf = fetchCsrf();
        mockMvc.perform(putJson(
                        "/api/v1/items/" + itemId,
                        itemJson(changedTitle, categoryId, 150, List.of(image.id())),
                        updateCsrf
                ).session(seller.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.title").value(changedTitle));
        mockMvc.perform(get("/api/v1/items/" + itemId))
                .andExpect(status().isNotFound());

        // 非本人不能编辑；管理员不能在没有原因时驳回。
        SessionInfo stranger = registerUser("路人同学");
        Csrf strangerCsrf = fetchCsrf();
        mockMvc.perform(putJson(
                        "/api/v1/items/" + itemId,
                        itemJson("越权编辑", categoryId, 1, List.of(image.id())),
                        strangerCsrf
                ).session(stranger.session()))
                .andExpect(status().isForbidden());

        Csrf rejectWithoutReasonCsrf = fetchCsrf();
        mockMvc.perform(postJson(
                        "/api/v1/admin/items/" + itemId + "/review",
                        "{\"decision\":\"REJECT\"}",
                        rejectWithoutReasonCsrf
                ).session(admin.session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("驳回时必须填写驳回原因"));

        Csrf rejectCsrf = fetchCsrf();
        mockMvc.perform(postJson(
                        "/api/v1/admin/items/" + itemId + "/review",
                        "{\"decision\":\"REJECT\",\"reason\":\"图片不清晰\"}",
                        rejectCsrf
                ).session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.rejectReason").value("图片不清晰"));

        // 卖家重新提交审核，再被批准。
        Csrf submitCsrf = fetchCsrf();
        mockMvc.perform(postWithCsrf("/api/v1/items/" + itemId + "/submit", submitCsrf)
                        .session(seller.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        Csrf approveAfterRejectCsrf = fetchCsrf();
        mockMvc.perform(postJson(
                        "/api/v1/admin/items/" + itemId + "/review",
                        "{\"decision\":\"APPROVE\"}",
                        approveAfterRejectCsrf
                ).session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ON_SALE"));

        // 卖家下架后公开不可见，再重新提交并被批准。
        Csrf offShelfCsrf = fetchCsrf();
        mockMvc.perform(postWithCsrf("/api/v1/items/" + itemId + "/off-shelf", offShelfCsrf)
                        .session(seller.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OFF_SHELF"));
        mockMvc.perform(get("/api/v1/items/" + itemId))
                .andExpect(status().isNotFound());

        Csrf resubmitCsrf = fetchCsrf();
        mockMvc.perform(postWithCsrf("/api/v1/items/" + itemId + "/submit", resubmitCsrf)
                        .session(seller.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"));
        Csrf finalApproveCsrf = fetchCsrf();
        mockMvc.perform(postJson(
                        "/api/v1/admin/items/" + itemId + "/review",
                        "{\"decision\":\"APPROVE\"}",
                        finalApproveCsrf
                ).session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ON_SALE"));

        // 软删除：公开/我的/管理端默认列表均不可见，管理员详情仍可追溯。
        Csrf deleteCsrf = fetchCsrf();
        mockMvc.perform(deleteWithCsrf("/api/v1/items/" + itemId, deleteCsrf)
                        .session(seller.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        mockMvc.perform(get("/api/v1/items/" + itemId))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/items/mine").session(seller.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
        mockMvc.perform(get("/api/v1/admin/items")
                        .param("keyword", changedTitle)
                        .session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
        mockMvc.perform(get("/api/v1/items/" + itemId).session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DELETED"));

        Long auditCount = adminAuditLogMapper.selectCount(new LambdaQueryWrapper<AdminAuditLog>()
                .eq(AdminAuditLog::getActionType, "ITEM_REVIEW")
                .eq(AdminAuditLog::getTargetType, "ITEM")
                .eq(AdminAuditLog::getTargetId, itemId));
        assertEquals(4L, auditCount);
    }

    @Test
    void searchFiltersSortingAndPaginationWork() throws Exception {
        List<Long> categories = categoryIds();
        long categoryId = categories.get(0);
        long otherCategoryId = categories.get(1);
        SessionInfo seller = registerUser("检索卖家");
        SessionInfo admin = adminLogin();

        UploadedImage image = uploadPng(seller);
        String prefix = "阶段二检索" + randomToken();
        long cheapId = createItem(seller, prefix + "-便宜", categoryId, 50, image, admin);
        long expensiveId = createItem(seller, prefix + "-贵", categoryId, 100, image, admin);

        mockMvc.perform(get("/api/v1/items/mine").session(seller.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2));

        mockMvc.perform(get("/api/v1/items")
                        .param("keyword", prefix)
                        .param("sort", "price_asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items[0].id").value((int) cheapId))
                .andExpect(jsonPath("$.data.items[0].pricePoints").value(50))
                .andExpect(jsonPath("$.data.items[1].id").value((int) expensiveId))
                .andExpect(jsonPath("$.data.items[1].pricePoints").value(100));

        mockMvc.perform(get("/api/v1/items")
                        .param("keyword", prefix)
                        .param("sort", "price_desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].pricePoints").value(100))
                .andExpect(jsonPath("$.data.items[1].pricePoints").value(50));

        mockMvc.perform(get("/api/v1/items")
                        .param("keyword", prefix)
                        .param("minPoints", "80"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].pricePoints").value(100));

        mockMvc.perform(get("/api/v1/items")
                        .param("keyword", prefix)
                        .param("maxPoints", "60"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].pricePoints").value(50));

        mockMvc.perform(get("/api/v1/items")
                        .param("keyword", prefix)
                        .param("categoryId", String.valueOf(categoryId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2));

        mockMvc.perform(get("/api/v1/items")
                        .param("keyword", prefix)
                        .param("categoryId", String.valueOf(otherCategoryId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));

        mockMvc.perform(get("/api/v1/items")
                        .param("keyword", prefix)
                        .param("sort", "price_asc")
                        .param("page", "2")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].pricePoints").value(100));

        mockMvc.perform(get("/api/v1/items")
                        .param("keyword", prefix)
                        .param("sort", "unsupported"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("不支持的排序方式"));

        mockMvc.perform(get("/api/v1/items")
                        .param("keyword", prefix)
                        .param("minPoints", "200")
                        .param("maxPoints", "100"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("最低积分不能高于最高积分"));
    }

    @Test
    void imageUploadValidationAndOwnershipRules() throws Exception {
        long categoryId = categoryIds().get(0);
        SessionInfo first = registerUser("上传卖家甲");
        SessionInfo second = registerUser("上传卖家乙");
        MockMultipartFile validFile = new MockMultipartFile(
                "file", "demo.png", "image/png", png(2, 2));

        // 有 CSRF 但无登录态：访问受保护接口应返回 401。
        Csrf anonymousCsrf = fetchCsrf();
        mockMvc.perform(multipart("/api/v1/files/images")
                        .file(validFile)
                        .cookie(anonymousCsrf.cookie())
                        .header("X-XSRF-TOKEN", anonymousCsrf.token()))
                .andExpect(status().isUnauthorized());

        // 有登录态但无 CSRF：403。
        mockMvc.perform(multipart("/api/v1/files/images")
                        .file(validFile)
                        .session(first.session()))
                .andExpect(status().isForbidden());

        // 缺少 file 部分。
        Csrf missingPartCsrf = fetchCsrf();
        mockMvc.perform(multipart("/api/v1/files/images")
                        .session(first.session())
                        .cookie(missingPartCsrf.cookie())
                        .header("X-XSRF-TOKEN", missingPartCsrf.token()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("缺少上传文件"));

        // 伪装成 PNG 的文本文件。
        MockMultipartFile fakePng = new MockMultipartFile(
                "file", "fake.png", "image/png", "这不是图片".getBytes(StandardCharsets.UTF_8));
        Csrf fakeCsrf = fetchCsrf();
        mockMvc.perform(multipart("/api/v1/files/images")
                        .file(fakePng)
                        .session(first.session())
                        .cookie(fakeCsrf.cookie())
                        .header("X-XSRF-TOKEN", fakeCsrf.token()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("仅支持 JPG 或 PNG 图片"));

        // 超宽图片（4097 > 4096）。
        MockMultipartFile widePng = new MockMultipartFile(
                "file", "wide.png", "image/png", png(4097, 1));
        Csrf wideCsrf = fetchCsrf();
        mockMvc.perform(multipart("/api/v1/files/images")
                        .file(widePng)
                        .session(first.session())
                        .cookie(wideCsrf.cookie())
                        .header("X-XSRF-TOKEN", wideCsrf.token()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("图片尺寸过大，请压缩后再上传"));

        UploadedImage image = uploadPng(first);

        // 不能使用别人上传的图片。
        Csrf secondCsrf = fetchCsrf();
        mockMvc.perform(postJson(
                        "/api/v1/items",
                        itemJson("借用图片-" + randomToken(), categoryId, 20, List.of(image.id())),
                        secondCsrf
                ).session(second.session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("只能使用自己上传的图片"));

        // 同一商品不能重复使用同一张图片。
        Csrf duplicateImageCsrf = fetchCsrf();
        mockMvc.perform(postJson(
                        "/api/v1/items",
                        itemJson("重复图片-" + randomToken(), categoryId, 20,
                                List.of(image.id(), image.id())),
                        duplicateImageCsrf
                ).session(first.session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("图片不能重复"));
    }

    @Test
    void adminCannotReviewOwnItemAndBannedSellerItemsAreHidden() throws Exception {
        List<Long> categories = categoryIds();
        long categoryId = categories.get(0);
        SessionInfo admin = adminLogin();

        // 管理员自己发布的商品也不能自审。
        UploadedImage adminImage = uploadPng(admin);
        Csrf adminCreateCsrf = fetchCsrf();
        MvcResult adminItemResult = mockMvc.perform(postJson(
                        "/api/v1/items",
                        itemJson("管理员自审-" + randomToken(), categoryId, 30, List.of(adminImage.id())),
                        adminCreateCsrf
                ).session(admin.session()))
                .andExpect(status().isCreated())
                .andReturn();
        long adminItemId = dataId(adminItemResult);

        Csrf selfReviewCsrf = fetchCsrf();
        mockMvc.perform(postJson(
                        "/api/v1/admin/items/" + adminItemId + "/review",
                        "{\"decision\":\"APPROVE\"}",
                        selfReviewCsrf
                ).session(admin.session()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("不能审核自己发布的商品"));

        Csrf adminDeleteCsrf = fetchCsrf();
        mockMvc.perform(deleteWithCsrf("/api/v1/items/" + adminItemId, adminDeleteCsrf)
                        .session(admin.session()))
                .andExpect(status().isOk());

        // 卖家被封禁后，即使商品仍是 ON_SALE，也不能再公开检索和查看。
        SessionInfo seller = registerUser("待封禁卖家");
        UploadedImage image = uploadPng(seller);
        String title = "封禁卖家商品-" + randomToken();
        long itemId = createItem(seller, title, categoryId, 88, image, admin);

        mockMvc.perform(get("/api/v1/items").param("keyword", title))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1));

        Csrf banCsrf = fetchCsrf();
        mockMvc.perform(patchJson(
                        "/api/v1/admin/users/" + seller.userId() + "/status",
                        "{\"status\":\"BANNED\"}",
                        banCsrf
                ).session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("BANNED"));

        mockMvc.perform(get("/api/v1/items").param("keyword", title))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
        mockMvc.perform(get("/api/v1/items/" + itemId))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/auth/me").session(seller.session()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/items/" + itemId).session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ON_SALE"));
    }

    private long createItem(
            SessionInfo seller,
            String title,
            long categoryId,
            int pricePoints,
            UploadedImage image,
            SessionInfo admin
    ) throws Exception {
        Csrf createCsrf = fetchCsrf();
        MvcResult result = mockMvc.perform(postJson(
                        "/api/v1/items",
                        itemJson(title, categoryId, pricePoints, List.of(image.id())),
                        createCsrf
                ).session(seller.session()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andReturn();
        long itemId = dataId(result);

        Csrf approveCsrf = fetchCsrf();
        mockMvc.perform(postJson(
                        "/api/v1/admin/items/" + itemId + "/review",
                        "{\"decision\":\"APPROVE\"}",
                        approveCsrf
                ).session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ON_SALE"));
        return itemId;
    }

    private UploadedImage uploadPng(SessionInfo session) throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "photo.png", "image/png", png(2, 2));
        Csrf csrf = fetchCsrf();
        MvcResult result = mockMvc.perform(multipart("/api/v1/files/images")
                        .file(file)
                        .session(session.session())
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.url").isNotEmpty())
                .andReturn();
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        long id = ((Number) JsonPath.read(body, "$.data.id")).longValue();
        String url = JsonPath.read(body, "$.data.url");
        assertNotNull(url);
        return new UploadedImage(id, url);
    }

    private byte[] png(int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, 0x2F7D6E);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }

    private List<Long> categoryIds() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/categories"))
                .andExpect(status().isOk())
                .andReturn();
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<Object> raw = JsonPath.read(body, "$.data");
        return raw.stream()
                .map(entry -> ((Number) ((java.util.Map<?, ?>) entry).get("id")).longValue())
                .toList();
    }

    private long dataId(MvcResult result) throws Exception {
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        return ((Number) JsonPath.read(body, "$.data.id")).longValue();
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

    private MockHttpServletRequestBuilder putJson(String path, String json, Csrf csrf) {
        return put(path)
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

    private String itemJson(String title, long categoryId, int pricePoints, List<Long> imageIds) {
        String ids = imageIds.stream().map(String::valueOf).reduce((left, right) -> left + "," + right).orElse("");
        return """
                {
                  "title":"%s",
                  "description":"阶段二集成测试商品描述",
                  "categoryId":%d,
                  "pricePoints":%d,
                  "condition":"GOOD",
                  "campusLocation":"图书馆一楼",
                  "imageIds":[%s]
                }
                """.formatted(title, categoryId, pricePoints, ids);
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
        return "stage2-" + randomToken() + "@example.edu.cn";
    }

    private String randomToken() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }

    private record Csrf(String token, Cookie cookie) {
    }

    private record SessionInfo(MockHttpSession session, long userId, String email) {
    }

    private record UploadedImage(long id, String url) {
    }
}
