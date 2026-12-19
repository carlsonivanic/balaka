package com.artivisi.accountingfinance.dto;

import com.artivisi.accountingfinance.entity.InventoryBalance;

import java.math.BigDecimal;
import java.util.UUID;

public record InventoryBalanceResponse(UUID productId, String productCode, String productName, String unit,
                                       BigDecimal quantity, BigDecimal averageCost, BigDecimal totalValue,
                                       boolean belowMinimum) {
    public static InventoryBalanceResponse from(InventoryBalance b) {
        var p = b.getProduct();
        return new InventoryBalanceResponse(p.getId(), p.getCode(), p.getName(), p.getUnit(), b.getQuantity(),
                b.getAverageCost(), b.getTotalCost(), b.isBelowMinimum());
    }
}
