package com.campusmarket.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.campusmarket.common.ApiResponse;
import com.campusmarket.dto.FileDtos.FileAssetView;
import com.campusmarket.security.UserPrincipal;
import com.campusmarket.service.FileAssetService;

@RestController
@RequestMapping("/api/v1/files")
public class FileController {

    private final FileAssetService fileAssetService;

    public FileController(FileAssetService fileAssetService) {
        this.fileAssetService = fileAssetService;
    }

    @PostMapping(value = "/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<FileAssetView>> uploadImage(
            @RequestPart("file") MultipartFile file,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(fileAssetService.upload(principal.id(), file)));
    }
}
