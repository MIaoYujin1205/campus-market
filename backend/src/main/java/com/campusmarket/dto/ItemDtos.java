package com.campusmarket.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.campusmarket.domain.CampusStatus;
import com.campusmarket.domain.ItemCondition;
import com.campusmarket.domain.ItemStatus;
import com.campusmarket.domain.ReviewDecision;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class ItemDtos {

    private ItemDtos() {
    }

    /**
     * 发布与编辑共用同一份校验规则。编辑会回到待审核状态，因此必须提交完整内容与图片。
     */
    public record SaveItemRequest(
            @NotBlank(message = "商品标题不能为空")
            @Size(max = 80, message = "商品标题不能超过 80 个字符")
            String title,

            @NotBlank(message = "商品描述不能为空")
            @Size(max = 2000, message = "商品描述不能超过 2000 个字符")
            String description,

            @NotNull(message = "请选择商品分类")
            Long categoryId,

            @NotNull(message = "请输入积分价格")
            @Min(value = 1, message = "积分价格必须大于 0")
            @Max(value = 1000000, message = "积分价格不能超过 1000000")
            Integer pricePoints,

            @NotNull(message = "请选择商品成色")
            ItemCondition condition,

            @Size(max = 80, message = "交易地点不能超过 80 个字符")
            String campusLocation,

            @NotEmpty(message = "请至少上传 1 张图片")
            @Size(max = 5, message = "最多上传 5 张图片")
            List<@NotNull(message = "图片不能为空") Long> imageIds
    ) {
    }

    public record ReviewItemRequest(
            @NotNull(message = "请选择审核结果")
            ReviewDecision decision,

            @Size(max = 300, message = "驳回原因不能超过 300 个字符")
            String reason
    ) {
    }

    public record ItemImageView(Long fileId, String url) {
    }

    /**
     * 商品详情页展示的卖家信息，刻意不包含邮箱、学号和任何联系方式。
     */
    public record SellerView(
            Long id,
            String nickname,
            CampusStatus campusStatus,
            String school,
            Integer creditScore
    ) {
    }

    public record ItemSummary(
            Long id,
            String title,
            Integer pricePoints,
            ItemCondition condition,
            ItemStatus status,
            Long categoryId,
            String categoryName,
            String coverUrl,
            Long sellerId,
            String sellerNickname,
            CampusStatus sellerCampusStatus,
            Integer sellerCreditScore,
            String rejectReason,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
    }

    public record ItemDetail(
            Long id,
            String title,
            String description,
            Integer pricePoints,
            ItemCondition condition,
            ItemStatus status,
            Long categoryId,
            String categoryName,
            String campusLocation,
            SellerView seller,
            List<ItemImageView> images,
            String rejectReason,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
    }
}
