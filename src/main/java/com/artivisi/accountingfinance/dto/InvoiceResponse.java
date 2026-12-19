package com.artivisi.accountingfinance.dto;

import com.artivisi.accountingfinance.entity.Invoice;
import com.artivisi.accountingfinance.entity.InvoiceLine;
import com.artivisi.accountingfinance.entity.InvoicePayment;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record InvoiceResponse(
    UUID id,
    String invoiceNumber,
    UUID clientId,
    String clientCode,
    String clientName,
    LocalDate invoiceDate,
    LocalDate dueDate,
    BigDecimal amount,
    BigDecimal taxAmount,
    BigDecimal totalAmount,
    BigDecimal paidAmount,
    BigDecimal balanceDue,
    String status,
    String notes,
    LocalDateTime sentAt,
    LocalDateTime paidAt,
    LocalDateTime createdAt,
    List<Line> lines,
    List<Payment> payments
) {
    public record Line(UUID id, String description, BigDecimal quantity, BigDecimal unitPrice, BigDecimal taxRate,
                       BigDecimal taxAmount, BigDecimal amount, UUID productId, String productCode) {
        static Line from(InvoiceLine l) {
            return new Line(l.getId(), l.getDescription(), l.getQuantity(), l.getUnitPrice(), l.getTaxRate(),
                    l.getTaxAmount(), l.getAmount(),
                    l.getProduct() != null ? l.getProduct().getId() : null,
                    l.getProduct() != null ? l.getProduct().getCode() : null);
        }
    }

    public record Payment(UUID id, LocalDate paymentDate, BigDecimal amount, BigDecimal pph23Withheld,
                          BigDecimal cashAmount, String paymentMethod, String referenceNumber, String notes) {
        static Payment from(InvoicePayment p) {
            return new Payment(p.getId(), p.getPaymentDate(), p.getAmount(), p.getPph23Withheld(), p.getCashAmount(),
                    p.getPaymentMethod().name(), p.getReferenceNumber(), p.getNotes());
        }
    }

    public static InvoiceResponse from(Invoice i) {
        return new InvoiceResponse(i.getId(), i.getInvoiceNumber(),
                i.getClient().getId(), i.getClient().getCode(), i.getClient().getName(),
                i.getInvoiceDate(), i.getDueDate(), i.getAmount(), i.getTaxAmount(), i.getTotalAmount(),
                i.getPaidAmount(), i.getBalanceDue(), i.getStatus().name(), i.getNotes(),
                i.getSentAt(), i.getPaidAt(), i.getCreatedAt(),
                i.getLines().stream().map(Line::from).toList(),
                i.getPayments().stream().map(Payment::from).toList());
    }
}
