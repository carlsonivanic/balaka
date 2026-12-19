package com.artivisi.accountingfinance.dto;

import com.artivisi.accountingfinance.entity.InventoryFifoLayer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record InventoryFifoLayerResponse(UUID id, LocalDate layerDate, BigDecimal originalQuantity,
                                         BigDecimal remainingQuantity, BigDecimal unitCost, boolean fullyConsumed) {
    public static InventoryFifoLayerResponse from(InventoryFifoLayer l) {
        return new InventoryFifoLayerResponse(l.getId(), l.getLayerDate(), l.getOriginalQuantity(),
                l.getRemainingQuantity(), l.getUnitCost(), l.isFullyConsumed());
    }
}
