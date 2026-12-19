package com.artivisi.accountingfinance.dto;

import com.artivisi.accountingfinance.entity.ProductCategory;

import java.util.UUID;

public record ProductCategoryResponse(UUID id, String code, String name, String description, String parentCode,
                                      boolean active) {
    public static ProductCategoryResponse from(ProductCategory c) {
        return new ProductCategoryResponse(c.getId(), c.getCode(), c.getName(), c.getDescription(),
                c.getParent() == null ? null : c.getParent().getCode(), c.isActive());
    }
}
