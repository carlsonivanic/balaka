package com.artivisi.accountingfinance.dto;

import com.artivisi.accountingfinance.entity.CostingMethod;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

/** Create/update body. Category and accounts are resolved by id or code; costingMethod defaults to WEIGHTED_AVERAGE. */
public record ProductRequest(
    @NotBlank(message = "Kode produk wajib diisi") @Size(max = 50, message = "Kode produk maksimal 50 karakter") String code,
    @NotBlank(message = "Nama produk wajib diisi") @Size(max = 200, message = "Nama produk maksimal 200 karakter") String name,
    @Size(max = 500, message = "Deskripsi maksimal 500 karakter") String description,
    @NotBlank(message = "Satuan wajib diisi") @Size(max = 20, message = "Satuan maksimal 20 karakter") String unit,
    UUID categoryId,
    String categoryCode,
    CostingMethod costingMethod,
    Boolean trackInventory,
    @PositiveOrZero(message = "Stok minimum tidak boleh negatif") BigDecimal minimumStock,
    @PositiveOrZero(message = "Harga jual tidak boleh negatif") BigDecimal sellingPrice,
    String inventoryAccountCode,
    String cogsAccountCode,
    String salesAccountCode,
    Boolean active
) {}
