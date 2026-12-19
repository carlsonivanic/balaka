package com.artivisi.accountingfinance.dto;

import com.artivisi.accountingfinance.entity.ChartOfAccount;
import com.artivisi.accountingfinance.entity.Product;

import java.math.BigDecimal;
import java.util.UUID;

public record ProductResponse(
    UUID id,
    String code,
    String name,
    String description,
    String unit,
    UUID categoryId,
    String categoryCode,
    String categoryName,
    String costingMethod,
    boolean trackInventory,
    BigDecimal minimumStock,
    BigDecimal sellingPrice,
    String inventoryAccountCode,
    String cogsAccountCode,
    String salesAccountCode,
    boolean active
) {
    public static ProductResponse from(Product p) {
        var c = p.getCategory();
        return new ProductResponse(p.getId(), p.getCode(), p.getName(), p.getDescription(), p.getUnit(),
                c == null ? null : c.getId(), c == null ? null : c.getCode(), c == null ? null : c.getName(),
                p.getCostingMethod().name(), p.isTrackInventory(), p.getMinimumStock(), p.getSellingPrice(),
                code(p.getInventoryAccount()), code(p.getCogsAccount()), code(p.getSalesAccount()), p.isActive());
    }

    private static String code(ChartOfAccount a) {
        return a == null ? null : a.getAccountCode();
    }
}
