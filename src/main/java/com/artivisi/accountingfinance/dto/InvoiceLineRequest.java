package com.artivisi.accountingfinance.dto;

import jakarta.validation.constraints.NotBlank;

import java.math.BigDecimal;
import java.util.UUID;

public record InvoiceLineRequest(
    @NotBlank(message = "Deskripsi wajib diisi") String description,
    BigDecimal quantity,
    BigDecimal unitPrice,
    BigDecimal taxRate,
    UUID productId,
    String productCode
) {}
