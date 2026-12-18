package com.campusmarket.dto;

public final class FileDtos {

    private FileDtos() {
    }

    public record FileAssetView(
            Long id,
            String url,
            String originalName,
            String contentType,
            long sizeBytes
    ) {
    }
}
