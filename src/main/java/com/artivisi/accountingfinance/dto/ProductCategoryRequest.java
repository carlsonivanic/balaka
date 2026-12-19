package com.artivisi.accountingfinance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProductCategoryRequest(
    @NotBlank(message = "Kode kategori wajib diisi") @Size(max = 20, message = "Kode kategori maksimal 20 karakter") String code,
    @NotBlank(message = "Nama kategori wajib diisi") @Size(max = 100, message = "Nama kategori maksimal 100 karakter") String name,
    @Size(max = 255, message = "Deskripsi maksimal 255 karakter") String description,
    String parentCode
) {}
