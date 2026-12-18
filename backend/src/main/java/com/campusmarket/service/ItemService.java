package com.campusmarket.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusmarket.common.BizException;
import com.campusmarket.common.PageResult;
import com.campusmarket.config.StorageProperties;
import com.campusmarket.domain.AdminAuditLog;
import com.campusmarket.domain.Category;
import com.campusmarket.domain.FileAsset;
import com.campusmarket.domain.Item;
import com.campusmarket.domain.ItemCondition;
import com.campusmarket.domain.ItemImage;
import com.campusmarket.domain.ItemStatus;
import com.campusmarket.domain.ReviewDecision;
import com.campusmarket.domain.User;
import com.campusmarket.domain.UserStatus;
import com.campusmarket.dto.ItemDtos.ItemDetail;
import com.campusmarket.dto.ItemDtos.ItemImageView;
import com.campusmarket.dto.ItemDtos.ItemSummary;
import com.campusmarket.dto.ItemDtos.ReviewItemRequest;
import com.campusmarket.dto.ItemDtos.SaveItemRequest;
import com.campusmarket.dto.ItemDtos.SellerView;
import com.campusmarket.mapper.AdminAuditLogMapper;
import com.campusmarket.mapper.CategoryMapper;
import com.campusmarket.mapper.FileAssetMapper;
import com.campusmarket.mapper.ItemImageMapper;
import com.campusmarket.mapper.ItemMapper;
import com.campusmarket.mapper.UserMapper;

/**
 * 商品发布、审核、上下架与公开检索的核心逻辑。
 *
 * 状态约定：
 * - 新建/编辑后进入 PENDING，必须重新审核；
 * - 只有管理员可以把 PENDING 改成 ON_SALE 或 REJECTED；
 * - 卖家可以在 ON_SALE 时下架，在 OFF_SHELF/REJECTED 时重新提交审核；
 * - 删除使用软删 DELETED，列表默认排除。
 *
 * 所有会改变状态的操作都先通过 selectByIdForUpdate 锁住商品行，防止并发审核与编辑互相覆盖。
 */
@Service
public class ItemService {

    private static final String ACTIVE_SELLER_SUBQUERY =
            "SELECT id FROM users WHERE status = 'ACTIVE'";
    private static final Set<String> SORTS = Set.of("latest", "price_asc", "price_desc");

    private final ItemMapper itemMapper;
    private final ItemImageMapper itemImageMapper;
    private final FileAssetMapper fileAssetMapper;
    private final CategoryMapper categoryMapper;
    private final UserMapper userMapper;
    private final AdminAuditLogMapper adminAuditLogMapper;
    private final StorageProperties storageProperties;

    public ItemService(
            ItemMapper itemMapper,
            ItemImageMapper itemImageMapper,
            FileAssetMapper fileAssetMapper,
            CategoryMapper categoryMapper,
            UserMapper userMapper,
            AdminAuditLogMapper adminAuditLogMapper,
            StorageProperties storageProperties
    ) {
        this.itemMapper = itemMapper;
        this.itemImageMapper = itemImageMapper;
        this.fileAssetMapper = fileAssetMapper;
        this.categoryMapper = categoryMapper;
        this.userMapper = userMapper;
        this.adminAuditLogMapper = adminAuditLogMapper;
        this.storageProperties = storageProperties;
    }

    public PageResult<ItemSummary> search(
            String keyword,
            Long categoryId,
            Integer minPoints,
            Integer maxPoints,
            String sort,
            long page,
            long size
    ) {
        String sortKey = normalizeSort(sort);
        if (minPoints != null && minPoints < 0) {
            throw new BizException(HttpStatus.BAD_REQUEST, "最低积分不能为负数");
        }
        if (maxPoints != null && maxPoints < 0) {
            throw new BizException(HttpStatus.BAD_REQUEST, "最高积分不能为负数");
        }
        if (categoryId != null && categoryId <= 0) {
            throw new BizException(HttpStatus.BAD_REQUEST, "商品分类参数不正确");
        }
        if (minPoints != null && maxPoints != null && minPoints > maxPoints) {
            throw new BizException(HttpStatus.BAD_REQUEST, "最低积分不能高于最高积分");
        }

        long safePage = normalizePage(page);
        long safeSize = normalizeSize(size);
        LambdaQueryWrapper<Item> query = Wrappers.<Item>lambdaQuery()
                .eq(Item::getStatus, ItemStatus.ON_SALE)
                .inSql(Item::getSellerId, ACTIVE_SELLER_SUBQUERY);

        if (keyword != null && !keyword.isBlank()) {
            String value = keyword.trim();
            query.and(wrapper -> wrapper.like(Item::getTitle, value)
                    .or()
                    .like(Item::getDescription, value));
        }
        if (categoryId != null) {
            query.eq(Item::getCategoryId, categoryId);
        }
        if (minPoints != null) {
            query.ge(Item::getPricePoints, minPoints);
        }
        if (maxPoints != null) {
            query.le(Item::getPricePoints, maxPoints);
        }
        applySort(query, sortKey);

        Page<Item> result = itemMapper.selectPage(new Page<>(safePage, safeSize), query);
        return new PageResult<>(toSummaries(result.getRecords()), safePage, safeSize, result.getTotal());
    }

    public PageResult<ItemSummary> listMine(Long sellerId, long page, long size) {
        long safePage = normalizePage(page);
        long safeSize = normalizeSize(size);
        LambdaQueryWrapper<Item> query = Wrappers.<Item>lambdaQuery()
                .eq(Item::getSellerId, sellerId)
                .ne(Item::getStatus, ItemStatus.DELETED)
                .orderByDesc(Item::getUpdatedAt)
                .orderByDesc(Item::getId);
        Page<Item> result = itemMapper.selectPage(new Page<>(safePage, safeSize), query);
        return new PageResult<>(toSummaries(result.getRecords()), safePage, safeSize, result.getTotal());
    }

    public PageResult<ItemSummary> adminList(ItemStatus status, String keyword, long page, long size) {
        long safePage = normalizePage(page);
        long safeSize = normalizeSize(size);
        LambdaQueryWrapper<Item> query = Wrappers.<Item>lambdaQuery();
        if (status != null) {
            query.eq(Item::getStatus, status);
        } else {
            query.ne(Item::getStatus, ItemStatus.DELETED);
        }
        if (keyword != null && !keyword.isBlank()) {
            query.like(Item::getTitle, keyword.trim());
        }
        query.orderByDesc(Item::getCreatedAt).orderByDesc(Item::getId);

        Page<Item> result = itemMapper.selectPage(new Page<>(safePage, safeSize), query);
        return new PageResult<>(toSummaries(result.getRecords()), safePage, safeSize, result.getTotal());
    }

    /**
     * 访客只能看到 ON_SALE 且卖家为 ACTIVE 的商品；
     * 卖家能看到自己的全部非删除商品；管理员能看到包含 DELETED 在内的所有商品。
     */
    public ItemDetail getDetail(Long itemId, Long viewerId, boolean admin) {
        Item item = itemMapper.selectById(itemId);
        if (item == null) {
            throw notFound();
        }
        if (!admin) {
            if (item.getStatus() == ItemStatus.DELETED) {
                throw notFound();
            }
            boolean owner = viewerId != null && viewerId.equals(item.getSellerId());
            if (!owner) {
                if (item.getStatus() != ItemStatus.ON_SALE) {
                    throw notFound();
                }
                User seller = userMapper.selectById(item.getSellerId());
                if (seller == null || seller.getStatus() != UserStatus.ACTIVE) {
                    throw notFound();
                }
            }
        }
        return toDetail(item);
    }

    @Transactional
    public ItemDetail create(Long sellerId, SaveItemRequest request) {
        NormalizedItem values = validateAndNormalize(sellerId, request);
        LocalDateTime now = LocalDateTime.now();

        Item item = new Item();
        item.setSellerId(sellerId);
        item.setCategoryId(values.categoryId());
        item.setTitle(values.title());
        item.setDescription(values.description());
        item.setPricePoints(values.pricePoints());
        item.setConditionLevel(values.condition());
        item.setCampusLocation(values.campusLocation());
        item.setStatus(ItemStatus.PENDING);
        item.setCreatedAt(now);
        item.setUpdatedAt(now);
        itemMapper.insert(item);

        insertImages(item.getId(), values.imageIds(), now);
        return getDetail(item.getId(), sellerId, false);
    }

    @Transactional
    public ItemDetail update(Long sellerId, Long itemId, SaveItemRequest request) {
        Item item = requireOwnedItem(sellerId, itemId);
        if (item.getStatus() == ItemStatus.RESERVED || item.getStatus() == ItemStatus.SOLD) {
            throw new BizException(HttpStatus.CONFLICT, "交易中或已售出的商品不能编辑");
        }
        NormalizedItem values = validateAndNormalize(sellerId, request);
        LocalDateTime now = LocalDateTime.now();

        itemMapper.update(null, Wrappers.<Item>lambdaUpdate()
                .eq(Item::getId, item.getId())
                .set(Item::getCategoryId, values.categoryId())
                .set(Item::getTitle, values.title())
                .set(Item::getDescription, values.description())
                .set(Item::getPricePoints, values.pricePoints())
                .set(Item::getConditionLevel, values.condition())
                .set(Item::getCampusLocation, values.campusLocation())
                .set(Item::getStatus, ItemStatus.PENDING)
                .set(Item::getRejectReason, null)
                .set(Item::getReviewAdminId, null)
                .set(Item::getReviewedAt, null)
                .set(Item::getUpdatedAt, now));

        itemImageMapper.delete(Wrappers.<ItemImage>lambdaQuery().eq(ItemImage::getItemId, itemId));
        insertImages(itemId, values.imageIds(), now);
        return getDetail(itemId, sellerId, false);
    }

    @Transactional
    public ItemDetail offShelf(Long sellerId, Long itemId) {
        Item item = requireOwnedItem(sellerId, itemId);
        if (item.getStatus() != ItemStatus.ON_SALE) {
            throw new BizException(HttpStatus.CONFLICT, "当前商品状态不能下架");
        }
        LocalDateTime now = LocalDateTime.now();
        itemMapper.update(null, Wrappers.<Item>lambdaUpdate()
                .eq(Item::getId, itemId)
                .set(Item::getStatus, ItemStatus.OFF_SHELF)
                .set(Item::getUpdatedAt, now));
        return getDetail(itemId, sellerId, false);
    }

    @Transactional
    public ItemDetail submit(Long sellerId, Long itemId) {
        Item item = requireOwnedItem(sellerId, itemId);
        if (item.getStatus() != ItemStatus.OFF_SHELF && item.getStatus() != ItemStatus.REJECTED) {
            throw new BizException(HttpStatus.CONFLICT, "当前商品状态不能重新提交审核");
        }
        LocalDateTime now = LocalDateTime.now();
        itemMapper.update(null, Wrappers.<Item>lambdaUpdate()
                .eq(Item::getId, itemId)
                .set(Item::getStatus, ItemStatus.PENDING)
                .set(Item::getRejectReason, null)
                .set(Item::getReviewAdminId, null)
                .set(Item::getReviewedAt, null)
                .set(Item::getUpdatedAt, now));
        return getDetail(itemId, sellerId, false);
    }

    @Transactional
    public void delete(Long sellerId, Long itemId) {
        Item item = requireOwnedItem(sellerId, itemId);
        if (item.getStatus() == ItemStatus.RESERVED || item.getStatus() == ItemStatus.SOLD) {
            throw new BizException(HttpStatus.CONFLICT, "交易中或已售出的商品不能删除");
        }
        itemMapper.update(null, Wrappers.<Item>lambdaUpdate()
                .eq(Item::getId, item.getId())
                .set(Item::getStatus, ItemStatus.DELETED)
                .set(Item::getUpdatedAt, LocalDateTime.now()));
    }

    @Transactional
    public ItemDetail review(Long adminId, Long itemId, ReviewItemRequest request) {
        if (request == null || request.decision() == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "请选择审核结果");
        }
        Item item = itemMapper.selectByIdForUpdate(itemId);
        if (item == null) {
            throw notFound();
        }
        if (item.getSellerId().equals(adminId)) {
            throw new BizException(HttpStatus.FORBIDDEN, "不能审核自己发布的商品");
        }
        if (item.getStatus() != ItemStatus.PENDING) {
            throw new BizException(HttpStatus.CONFLICT, "只有待审核商品可以审核");
        }

        boolean approved = request.decision() == ReviewDecision.APPROVE;
        String rejectReason = null;
        if (!approved) {
            String reason = request.reason() == null ? "" : request.reason().trim();
            if (reason.isEmpty()) {
                throw new BizException(HttpStatus.BAD_REQUEST, "驳回时必须填写驳回原因");
            }
            if (reason.length() > 300) {
                throw new BizException(HttpStatus.BAD_REQUEST, "驳回原因不能超过 300 个字符");
            }
            rejectReason = reason;
        }

        LocalDateTime now = LocalDateTime.now();
        itemMapper.update(null, Wrappers.<Item>lambdaUpdate()
                .eq(Item::getId, itemId)
                .set(Item::getStatus, approved ? ItemStatus.ON_SALE : ItemStatus.REJECTED)
                .set(Item::getRejectReason, rejectReason)
                .set(Item::getReviewAdminId, adminId)
                .set(Item::getReviewedAt, now)
                .set(Item::getUpdatedAt, now));

        AdminAuditLog auditLog = new AdminAuditLog();
        auditLog.setAdminId(adminId);
        auditLog.setActionType("ITEM_REVIEW");
        auditLog.setTargetType("ITEM");
        auditLog.setTargetId(itemId);
        auditLog.setDetail(approved ? "APPROVE" : "REJECT: " + rejectReason);
        auditLog.setCreatedAt(now);
        adminAuditLogMapper.insert(auditLog);

        return getDetail(itemId, null, true);
    }

    private NormalizedItem validateAndNormalize(Long sellerId, SaveItemRequest request) {
        if (request == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "请求参数不能为空");
        }
        String title = request.title() == null ? "" : request.title().trim();
        if (title.isEmpty()) {
            throw new BizException(HttpStatus.BAD_REQUEST, "商品标题不能为空");
        }
        if (title.length() > 80) {
            throw new BizException(HttpStatus.BAD_REQUEST, "商品标题不能超过 80 个字符");
        }
        String description = request.description() == null ? "" : request.description().trim();
        if (description.isEmpty()) {
            throw new BizException(HttpStatus.BAD_REQUEST, "商品描述不能为空");
        }
        if (description.length() > 2000) {
            throw new BizException(HttpStatus.BAD_REQUEST, "商品描述不能超过 2000 个字符");
        }
        if (request.pricePoints() == null || request.pricePoints() <= 0 || request.pricePoints() > 1_000_000) {
            throw new BizException(HttpStatus.BAD_REQUEST, "积分价格必须在 1 到 1000000 之间");
        }
        if (request.condition() == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "请选择商品成色");
        }

        Category category = request.categoryId() == null ? null : categoryMapper.selectById(request.categoryId());
        if (category == null || !Boolean.TRUE.equals(category.getEnabled())) {
            throw new BizException(HttpStatus.BAD_REQUEST, "商品分类不存在或已停用");
        }

        String campusLocation = request.campusLocation() == null ? null : request.campusLocation().trim();
        if (campusLocation != null && campusLocation.isEmpty()) {
            campusLocation = null;
        }
        if (campusLocation != null && campusLocation.length() > 80) {
            throw new BizException(HttpStatus.BAD_REQUEST, "交易地点不能超过 80 个字符");
        }

        List<Long> imageIds = normalizeImageIds(request.imageIds());
        List<FileAsset> assets = fileAssetMapper.selectBatchIds(imageIds);
        if (assets.size() != imageIds.size()) {
            throw new BizException(HttpStatus.BAD_REQUEST, "图片不存在，请重新上传");
        }
        for (FileAsset asset : assets) {
            if (!sellerId.equals(asset.getUploaderId())) {
                throw new BizException(HttpStatus.BAD_REQUEST, "只能使用自己上传的图片");
            }
        }
        return new NormalizedItem(
                title,
                description,
                request.categoryId(),
                request.pricePoints(),
                request.condition(),
                campusLocation,
                imageIds
        );
    }

    private List<Long> normalizeImageIds(List<Long> imageIds) {
        if (imageIds == null || imageIds.isEmpty()) {
            throw new BizException(HttpStatus.BAD_REQUEST, "请至少上传 1 张图片");
        }
        if (imageIds.size() > storageProperties.maxImagesPerItem()) {
            throw new BizException(HttpStatus.BAD_REQUEST,
                    "最多上传 " + storageProperties.maxImagesPerItem() + " 张图片");
        }
        LinkedHashSet<Long> unique = new LinkedHashSet<>();
        for (Long id : imageIds) {
            if (id == null) {
                throw new BizException(HttpStatus.BAD_REQUEST, "图片不能为空");
            }
            if (!unique.add(id)) {
                throw new BizException(HttpStatus.BAD_REQUEST, "图片不能重复");
            }
        }
        return new ArrayList<>(unique);
    }

    private Item requireOwnedItem(Long sellerId, Long itemId) {
        Item item = itemMapper.selectByIdForUpdate(itemId);
        if (item == null || item.getStatus() == ItemStatus.DELETED) {
            throw notFound();
        }
        if (!item.getSellerId().equals(sellerId)) {
            throw new BizException(HttpStatus.FORBIDDEN, "无权操作该商品");
        }
        return item;
    }

    private void insertImages(Long itemId, List<Long> imageIds, LocalDateTime createdAt) {
        for (int index = 0; index < imageIds.size(); index++) {
            ItemImage image = new ItemImage();
            image.setItemId(itemId);
            image.setFileAssetId(imageIds.get(index));
            image.setSortOrder(index);
            image.setCreatedAt(createdAt);
            itemImageMapper.insert(image);
        }
    }

    private ItemDetail toDetail(Item item) {
        User seller = userMapper.selectById(item.getSellerId());
        Category category = categoryMapper.selectById(item.getCategoryId());

        List<ItemImage> itemImages = itemImageMapper.selectList(Wrappers.<ItemImage>lambdaQuery()
                .eq(ItemImage::getItemId, item.getId())
                .orderByAsc(ItemImage::getSortOrder)
                .orderByAsc(ItemImage::getId));
        Map<Long, FileAsset> assets = loadAssets(itemImages.stream()
                .map(ItemImage::getFileAssetId)
                .collect(Collectors.toSet()));
        List<ItemImageView> images = itemImages.stream()
                .map(image -> new ItemImageView(
                        image.getFileAssetId(),
                        assetUrl(assets.get(image.getFileAssetId()))))
                .toList();

        SellerView sellerView = seller == null ? null : new SellerView(
                seller.getId(),
                seller.getNickname(),
                seller.getCampusStatus(),
                seller.getSchool(),
                seller.getCreditScore()
        );
        return new ItemDetail(
                item.getId(),
                item.getTitle(),
                item.getDescription(),
                item.getPricePoints(),
                item.getConditionLevel(),
                item.getStatus(),
                item.getCategoryId(),
                category == null ? null : category.getName(),
                item.getCampusLocation(),
                sellerView,
                images,
                item.getRejectReason(),
                item.getCreatedAt(),
                item.getUpdatedAt()
        );
    }

    private List<ItemSummary> toSummaries(List<Item> items) {
        if (items.isEmpty()) {
            return List.of();
        }
        Set<Long> sellerIds = items.stream().map(Item::getSellerId).collect(Collectors.toSet());
        Set<Long> categoryIds = items.stream().map(Item::getCategoryId).collect(Collectors.toSet());
        Map<Long, User> sellers = loadUsers(sellerIds);
        Map<Long, Category> categories = loadCategories(categoryIds);

        List<Long> itemIds = items.stream().map(Item::getId).toList();
        List<ItemImage> images = itemImageMapper.selectList(Wrappers.<ItemImage>lambdaQuery()
                .in(ItemImage::getItemId, itemIds)
                .orderByAsc(ItemImage::getSortOrder)
                .orderByAsc(ItemImage::getId));
        Map<Long, Long> coverIds = new HashMap<>();
        for (ItemImage image : images) {
            coverIds.putIfAbsent(image.getItemId(), image.getFileAssetId());
        }
        Map<Long, FileAsset> assets = loadAssets(coverIds.values());

        return items.stream().map(item -> {
            User seller = sellers.get(item.getSellerId());
            Category category = categories.get(item.getCategoryId());
            FileAsset cover = coverIds.containsKey(item.getId()) ? assets.get(coverIds.get(item.getId())) : null;
            return new ItemSummary(
                    item.getId(),
                    item.getTitle(),
                    item.getPricePoints(),
                    item.getConditionLevel(),
                    item.getStatus(),
                    item.getCategoryId(),
                    category == null ? null : category.getName(),
                    assetUrl(cover),
                    item.getSellerId(),
                    seller == null ? null : seller.getNickname(),
                    seller == null ? null : seller.getCampusStatus(),
                    seller == null ? null : seller.getCreditScore(),
                    item.getRejectReason(),
                    item.getCreatedAt(),
                    item.getUpdatedAt()
            );
        }).toList();
    }

    private Map<Long, User> loadUsers(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return userMapper.selectBatchIds(new HashSet<>(ids)).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
    }

    private Map<Long, Category> loadCategories(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return categoryMapper.selectBatchIds(new HashSet<>(ids)).stream()
                .collect(Collectors.toMap(Category::getId, Function.identity()));
    }

    private Map<Long, FileAsset> loadAssets(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return fileAssetMapper.selectBatchIds(new HashSet<>(ids)).stream()
                .collect(Collectors.toMap(FileAsset::getId, Function.identity()));
    }

    private String assetUrl(FileAsset asset) {
        return asset == null ? null : "/uploads/" + asset.getStorageKey();
    }

    private void applySort(LambdaQueryWrapper<Item> query, String sortKey) {
        switch (sortKey) {
            case "price_asc" -> query.orderByAsc(Item::getPricePoints).orderByAsc(Item::getId);
            case "price_desc" -> query.orderByDesc(Item::getPricePoints).orderByDesc(Item::getId);
            default -> query.orderByDesc(Item::getCreatedAt).orderByDesc(Item::getId);
        }
    }

    private String normalizeSort(String sort) {
        String value = sort == null || sort.isBlank() ? "latest" : sort.trim();
        if (!SORTS.contains(value)) {
            throw new BizException(HttpStatus.BAD_REQUEST, "不支持的排序方式");
        }
        return value;
    }

    private long normalizePage(long page) {
        return Math.max(1, page);
    }

    private long normalizeSize(long size) {
        return Math.min(100, Math.max(1, size));
    }

    private BizException notFound() {
        return new BizException(HttpStatus.NOT_FOUND, "商品不存在");
    }

    private record NormalizedItem(
            String title,
            String description,
            Long categoryId,
            Integer pricePoints,
            ItemCondition condition,
            String campusLocation,
            List<Long> imageIds
    ) {
    }
}
