package com.campusmarket.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.Iterator;
import java.util.UUID;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.campusmarket.common.BizException;
import com.campusmarket.config.StorageProperties;
import com.campusmarket.domain.FileAsset;
import com.campusmarket.dto.FileDtos.FileAssetView;
import com.campusmarket.mapper.FileAssetMapper;
import com.campusmarket.security.UploadRateLimitService;

/**
 * 本地图片上传。只接受 JPG/PNG，并通过文件头而不是文件名判断类型。
 * 先写磁盘再落库；若落库失败会删除刚写入的文件，避免产生无主文件。
 */
@Service
public class FileAssetService {

    private static final Logger log = LoggerFactory.getLogger(FileAssetService.class);

    private final FileAssetMapper fileAssetMapper;
    private final StorageProperties storageProperties;
    private final UploadRateLimitService uploadRateLimitService;
    private final Path uploadRoot;

    public FileAssetService(
            FileAssetMapper fileAssetMapper,
            StorageProperties storageProperties,
            UploadRateLimitService uploadRateLimitService
    ) {
        this.fileAssetMapper = fileAssetMapper;
        this.storageProperties = storageProperties;
        this.uploadRateLimitService = uploadRateLimitService;
        this.uploadRoot = Paths.get(storageProperties.uploadDir()).toAbsolutePath().normalize();
    }

    public FileAssetView upload(Long uploaderId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(HttpStatus.BAD_REQUEST, "请选择要上传的图片");
        }
        uploadRateLimitService.checkAllowed(uploaderId);

        long declaredSize = file.getSize();
        if (declaredSize > storageProperties.maxImageBytes()) {
            throw new BizException(HttpStatus.PAYLOAD_TOO_LARGE, "图片不能超过 " + maxImageMegabytes() + " MB");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new BizException(HttpStatus.INTERNAL_SERVER_ERROR, "读取上传文件失败");
        }
        if (bytes.length == 0 || bytes.length > storageProperties.maxImageBytes()) {
            throw new BizException(HttpStatus.PAYLOAD_TOO_LARGE, "图片不能超过 " + maxImageMegabytes() + " MB");
        }

        ImageFormat format = detectFormat(bytes);
        checkDimensions(bytes);

        String originalName = sanitizeOriginalName(file.getOriginalFilename());
        String storageKey = "images/" + UUID.randomUUID() + "." + format.extension();
        Path target = uploadRoot.resolve(storageKey).normalize();
        if (!target.startsWith(uploadRoot)) {
            throw new BizException(HttpStatus.BAD_REQUEST, "非法的图片存储路径");
        }

        try {
            Files.createDirectories(target.getParent());
            Files.write(target, bytes, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (IOException ex) {
            log.error("保存上传图片失败: uploaderId={}, storageKey={}", uploaderId, storageKey, ex);
            throw new BizException(HttpStatus.INTERNAL_SERVER_ERROR, "图片保存失败，请稍后重试");
        }

        FileAsset asset = new FileAsset();
        asset.setUploaderId(uploaderId);
        asset.setStorageKey(storageKey);
        asset.setOriginalName(originalName);
        asset.setContentType(format.contentType());
        asset.setSizeBytes((long) bytes.length);
        asset.setCreatedAt(LocalDateTime.now());
        try {
            fileAssetMapper.insert(asset);
        } catch (RuntimeException ex) {
            // 数据库写入失败时回滚磁盘文件，避免留下无主资源。
            try {
                Files.deleteIfExists(target);
            } catch (IOException cleanupEx) {
                log.warn("清理失败的上传文件时出错: {}", target, cleanupEx);
            }
            throw ex;
        }

        uploadRateLimitService.recordUpload(uploaderId);
        return new FileAssetView(
                asset.getId(),
                "/uploads/" + storageKey,
                originalName,
                format.contentType(),
                bytes.length
        );
    }

    private ImageFormat detectFormat(byte[] bytes) {
        if (bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF) {
            return new ImageFormat("jpg", "image/jpeg");
        }
        if (bytes.length >= 8
                && (bytes[0] & 0xFF) == 0x89
                && bytes[1] == 0x50
                && bytes[2] == 0x4E
                && bytes[3] == 0x47
                && bytes[4] == 0x0D
                && bytes[5] == 0x0A
                && bytes[6] == 0x1A
                && bytes[7] == 0x0A) {
            return new ImageFormat("png", "image/png");
        }
        throw new BizException(HttpStatus.BAD_REQUEST, "仅支持 JPG 或 PNG 图片");
    }

    /**
     * 只解析图片头部拿宽高，不把用户文件完整解码成 BufferedImage，减少内存占用。
     */
    private void checkDimensions(byte[] bytes) {
        try (ImageInputStream imageInput = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (imageInput == null) {
                throw new BizException(HttpStatus.BAD_REQUEST, "无法解析图片文件");
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(imageInput);
            if (!readers.hasNext()) {
                throw new BizException(HttpStatus.BAD_REQUEST, "无法解析图片文件");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(imageInput, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0
                        || width > storageProperties.maxImageDimension()
                        || height > storageProperties.maxImageDimension()
                        || (long) width * height > storageProperties.maxImagePixels()) {
                    throw new BizException(HttpStatus.BAD_REQUEST, "图片尺寸过大，请压缩后再上传");
                }
            } finally {
                reader.dispose();
            }
        } catch (BizException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new BizException(HttpStatus.BAD_REQUEST, "无法解析图片文件");
        }
    }

    private String sanitizeOriginalName(String name) {
        String value = name == null ? "" : name.replace('\\', '/');
        int slash = value.lastIndexOf('/');
        if (slash >= 0) {
            value = value.substring(slash + 1);
        }
        value = value.replace("\r", "").replace("\n", "").trim();
        if (value.isEmpty()) {
            value = "image";
        }
        return value.length() > 120 ? value.substring(0, 120) : value;
    }

    private long maxImageMegabytes() {
        return Math.max(1, storageProperties.maxImageBytes() / (1024 * 1024));
    }

    private record ImageFormat(String extension, String contentType) {
    }
}
