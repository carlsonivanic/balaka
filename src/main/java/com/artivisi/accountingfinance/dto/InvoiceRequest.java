package com.artivisi.accountingfinance.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Create/update body. Client by clientId or clientCode; lines optional when amount is given. */
public record InvoiceRequest(
    UUID clientId,
    String clientCode,
    @Size(max = 50, message = "Nomor invoice maksimal 50 karakter") String invoiceNumber,
    @NotNull(message = "Tanggal invoice wajib diisi") LocalDate invoiceDate,
    @NotNull(message = "Tanggal jatuh tempo wajib diisi") LocalDate dueDate,
    BigDecimal amount,
    String notes,
    @Valid List<InvoiceLineRequest> lines
) {}
