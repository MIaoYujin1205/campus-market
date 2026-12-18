package com.campusmarket.dto;

public final class CategoryDtos {

    private CategoryDtos() {
    }

    public record CategoryView(Long id, String name) {
    }
}
