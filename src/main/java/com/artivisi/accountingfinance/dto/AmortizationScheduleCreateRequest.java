package com.artivisi.accountingfinance.dto;

import com.artivisi.accountingfinance.enums.AmortizationFrequency;
import com.artivisi.accountingfinance.enums.ScheduleType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record AmortizationScheduleCreateRequest(
    @NotBlank @Size(max = 50) String code,
    @NotBlank @Size(max = 255) String name,
    String description,
    @NotNull ScheduleType scheduleType,
    @NotBlank String sourceAccountCode,
    @NotBlank String targetAccountCode,
    @NotNull @DecimalMin("0.01") BigDecimal totalAmount,
    @NotNull LocalDate startDate,
    @NotNull LocalDate endDate,
    @NotNull AmortizationFrequency frequency,
    Boolean autoPost,
    @Min(1) @Max(28) Integer postDay
) {}
