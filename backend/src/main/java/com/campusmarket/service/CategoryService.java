package com.campusmarket.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campusmarket.domain.Category;
import com.campusmarket.dto.CategoryDtos.CategoryView;
import com.campusmarket.mapper.CategoryMapper;

@Service
public class CategoryService {

    private final CategoryMapper categoryMapper;

    public CategoryService(CategoryMapper categoryMapper) {
        this.categoryMapper = categoryMapper;
    }

    public List<CategoryView> listEnabled() {
        return categoryMapper.selectList(Wrappers.<Category>lambdaQuery()
                        .eq(Category::getEnabled, true)
                        .orderByAsc(Category::getSortOrder)
                        .orderByAsc(Category::getId))
                .stream()
                .map(category -> new CategoryView(category.getId(), category.getName()))
                .toList();
    }
}
