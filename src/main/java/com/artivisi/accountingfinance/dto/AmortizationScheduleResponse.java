package com.artivisi.accountingfinance.dto;

import com.artivisi.accountingfinance.entity.AmortizationEntry;
import com.artivisi.accountingfinance.entity.AmortizationSchedule;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Schedule view; {@code entries} is null in list responses and filled in detail/create responses. */
public record AmortizationScheduleResponse(
    UUID id,
    String code,
    String name,
    String description,
    String scheduleType,
    String sourceAccountCode,
    String sourceAccountName,
    String targetAccountCode,
    String targetAccountName,
    BigDecimal totalAmount,
    BigDecimal periodAmount,
    LocalDate startDate,
    LocalDate endDate,
    String frequency,
    int totalPeriods,
    int completedPeriods,
    BigDecimal amortizedAmount,
    BigDecimal remainingAmount,
    boolean autoPost,
    Integer postDay,
    String status,
    LocalDateTime createdAt,
    List<Entry> entries
) {
    public record Entry(
        UUID id,
        int periodNumber,
        LocalDate periodStart,
        LocalDate periodEnd,
        BigDecimal amount,
        String status,
        String journalNumber,
        LocalDateTime postedAt
    ) {
        public static Entry from(AmortizationEntry e) {
            return new Entry(e.getId(), e.getPeriodNumber(), e.getPeriodStart(), e.getPeriodEnd(),
                    e.getAmount(), e.getStatus().name(), e.getJournalNumber(), e.getPostedAt());
        }
    }

    public static AmortizationScheduleResponse from(AmortizationSchedule s) {
        return from(s, null);
    }

    public static AmortizationScheduleResponse from(AmortizationSchedule s, List<AmortizationEntry> entries) {
        return new AmortizationScheduleResponse(
                s.getId(), s.getCode(), s.getName(), s.getDescription(), s.getScheduleType().name(),
                s.getSourceAccount().getAccountCode(), s.getSourceAccount().getAccountName(),
                s.getTargetAccount().getAccountCode(), s.getTargetAccount().getAccountName(),
                s.getTotalAmount(), s.getPeriodAmount(), s.getStartDate(), s.getEndDate(),
                s.getFrequency().name(), s.getTotalPeriods(), s.getCompletedPeriods(),
                s.getAmortizedAmount(), s.getRemainingAmount(), Boolean.TRUE.equals(s.getAutoPost()),
                s.getPostDay(), s.getStatus().name(), s.getCreatedAt(),
                entries == null ? null : entries.stream().map(Entry::from).toList());
    }
}
