package com.artivisi.accountingfinance.dto;

import com.artivisi.accountingfinance.enums.PayeeType;
import com.artivisi.accountingfinance.enums.WithholdingTreatment;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record VendorRequest(
    @NotBlank(message = "Kode vendor wajib diisi") @Size(max = 50, message = "Kode vendor maksimal 50 karakter") String code,
    @NotBlank(message = "Nama vendor wajib diisi") @Size(max = 255, message = "Nama vendor maksimal 255 karakter") String name,
    @Size(max = 255, message = "Nama kontak maksimal 255 karakter") String contactPerson,
    @Email(message = "Format email tidak valid") @Size(max = 255, message = "Email maksimal 255 karakter") String email,
    @Size(max = 50, message = "Nomor telepon maksimal 50 karakter") String phone,
    String address,
    String notes,
    @Size(max = 20, message = "NPWP maksimal 20 karakter") String npwp,
    @Size(max = 22, message = "NITKU maksimal 22 karakter") String nitku,
    @Size(max = 16, message = "NIK maksimal 16 karakter") String nik,
    @Size(max = 10, message = "Tipe ID maksimal 10 karakter") String idType,
    PayeeType payeeType,
    WithholdingTreatment defaultWithholding,
    @Size(max = 20, message = "Kode objek pajak maksimal 20 karakter") String defaultTaxObjectCode,
    @Size(max = 2, message = "Kode negara 2 huruf") String countryCode,
    @Size(max = 50, message = "TIN luar negeri maksimal 50 karakter") String foreignTin,
    BigDecimal treatyRate,
    @Size(max = 50, message = "Nomor DGT maksimal 50 karakter") String dgtFormNumber,
    LocalDate dgtValidUntil,
    String defaultExpenseAccountCode,
    Integer paymentTermDays,
    @Size(max = 100, message = "Nama bank maksimal 100 karakter") String bankName,
    @Size(max = 50, message = "Nomor rekening maksimal 50 karakter") String bankAccountNumber,
    @Size(max = 255, message = "Nama pemilik rekening maksimal 255 karakter") String bankAccountName
) {}
