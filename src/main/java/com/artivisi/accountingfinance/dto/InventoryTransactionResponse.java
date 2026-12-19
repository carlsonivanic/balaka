package com.artivisi.accountingfinance.dto;

import com.artivisi.accountingfinance.entity.InventoryTransaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record InventoryTransactionResponse(
    UUID id,
    UUID productId,
    String productCode,
    String productName,
    String transactionType,
    LocalDate transactionDate,
    BigDecimal quantity,
    BigDecimal unitCost,
    BigDecimal totalCost,
    BigDecimal unitPrice,
    String referenceNumber,
    String notes,
    BigDecimal balanceAfter,
    BigDecimal totalCostAfter,
    String createdBy,
    UUID journalTransactionId,
    String journalTransactionNumber,
    String journalStatus
) {
    public static InventoryTransactionResponse from(InventoryTransaction t) {
        var j = t.getTransaction();
        return new InventoryTransactionResponse(t.getId(), t.getProduct().getId(), t.getProduct().getCode(),
                t.getProduct().getName(), t.getTransactionType().name(), t.getTransactionDate(), t.getQuantity(),
                t.getUnitCost(), t.getTotalCost(), t.getUnitPrice(), t.getReferenceNumber(), t.getNotes(),
                t.getBalanceAfter(), t.getTotalCostAfter(), t.getCreatedBy(),
                j == null ? null : j.getId(), j == null ? null : j.getTransactionNumber(),
                j == null ? null : j.getStatus().name());
    }
}
