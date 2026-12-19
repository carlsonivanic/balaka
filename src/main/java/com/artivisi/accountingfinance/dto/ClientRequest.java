package com.artivisi.accountingfinance.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ClientRequest(
    @NotBlank(message = "Kode klien wajib diisi")
    @Size(max = 50, message = "Kode klien maksimal 50 karakter") String code,
    @NotBlank(message = "Nama klien wajib diisi")
    @Size(max = 255, message = "Nama klien maksimal 255 karakter") String name,
    @Size(max = 255, message = "Nama kontak maksimal 255 karakter") String contactPerson,
    @Email(message = "Format email tidak valid")
    @Size(max = 255, message = "Email maksimal 255 karakter") String email,
    @Size(max = 50, message = "Nomor telepon maksimal 50 karakter") String phone,
    String address,
    String notes,
    @Pattern(regexp = "^$|^\\d{2}\\.\\d{3}\\.\\d{3}\\.\\d-\\d{3}\\.\\d{3}$|^\\d{16}$",
            message = "Format NPWP tidak valid (XX.XXX.XXX.X-XXX.XXX atau 16 digit)")
    @Size(max = 20, message = "NPWP maksimal 20 karakter") String npwp,
    @Size(max = 22, message = "NITKU maksimal 22 karakter") String nitku,
    @Size(max = 16, message = "NIK maksimal 16 karakter") String nik,
    @Size(max = 10, message = "Tipe ID maksimal 10 karakter") String idType
) {}
