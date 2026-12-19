package com.artivisi.accountingfinance.dto;

import com.artivisi.accountingfinance.enums.PaymentMethod;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record InvoicePaymentRequest(
    @NotNull(message = "Tanggal pembayaran wajib diisi") LocalDate paymentDate,
    @NotNull(message = "Jumlah pembayaran wajib diisi")
    @Positive(message = "Jumlah pembayaran harus lebih dari 0") BigDecimal amount,
    @NotNull(message = "Metode pembayaran wajib diisi") PaymentMethod paymentMethod,
    BigDecimal pph23Withheld,
    @Size(max = 100, message = "Nomor referensi maksimal 100 karakter") String referenceNumber,
    String notes
) {}
