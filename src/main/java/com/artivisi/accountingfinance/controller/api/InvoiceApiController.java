package com.artivisi.accountingfinance.controller.api;

import com.artivisi.accountingfinance.dto.InvoiceLineRequest;
import com.artivisi.accountingfinance.dto.InvoicePaymentRequest;
import com.artivisi.accountingfinance.dto.InvoiceRequest;
import com.artivisi.accountingfinance.dto.InvoiceResponse;
import com.artivisi.accountingfinance.entity.Client;
import com.artivisi.accountingfinance.entity.Invoice;
import com.artivisi.accountingfinance.entity.InvoiceLine;
import com.artivisi.accountingfinance.entity.InvoicePayment;
import com.artivisi.accountingfinance.enums.InvoiceStatus;
import com.artivisi.accountingfinance.security.Permission;
import com.artivisi.accountingfinance.service.ClientService;
import com.artivisi.accountingfinance.service.InvoiceService;
import com.artivisi.accountingfinance.service.ProductService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/invoices")
@Tag(name = "Invoices", description = "Customer invoices: draft, send (revenue recognition draft), payments, cancel")
@RequiredArgsConstructor
public class InvoiceApiController {

    private final InvoiceService invoiceService;
    private final ClientService clientService;
    private final ProductService productService;

    @GetMapping
    @PreAuthorize("hasAuthority('SCOPE_invoices:read')")
    public ResponseEntity<Map<String, Object>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) UUID clientId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        InvoiceStatus invoiceStatus = status == null || status.isBlank() ? null : InvoiceStatus.valueOf(status.toUpperCase());
        Page<Invoice> invoices = invoiceService.findByFilters(invoiceStatus, clientId, null, PageRequest.of(page, size));
        return ResponseEntity.ok(Map.of(
                "items", invoices.getContent().stream().map(InvoiceResponse::from).toList(),
                "totalElements", invoices.getTotalElements(),
                "totalPages", invoices.getTotalPages(),
                "currentPage", invoices.getNumber(),
                "pageSize", invoices.getSize()));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('SCOPE_invoices:read')")
    public ResponseEntity<InvoiceResponse> get(@PathVariable UUID id) {
        return ResponseEntity.ok(InvoiceResponse.from(invoiceService.findById(id)));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('SCOPE_invoices:write') and hasAuthority('" + Permission.INVOICE_CREATE + "')")
    public ResponseEntity<InvoiceResponse> create(@Valid @RequestBody InvoiceRequest request) {
        List<InvoiceLine> lines = buildLines(request);
        validateAmount(request, lines);
        Invoice created = invoiceService.create(toEntity(request, request.invoiceNumber()), lines);
        return ResponseEntity.status(HttpStatus.CREATED).body(InvoiceResponse.from(created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('SCOPE_invoices:write') and hasAuthority('" + Permission.INVOICE_EDIT + "')")
    public ResponseEntity<InvoiceResponse> update(@PathVariable UUID id, @Valid @RequestBody InvoiceRequest request) {
        Invoice existing = invoiceService.findById(id);
        List<InvoiceLine> lines = buildLines(request);
        validateAmount(request, lines);
        String number = request.invoiceNumber() == null || request.invoiceNumber().isBlank()
                ? existing.getInvoiceNumber() : request.invoiceNumber();
        Invoice updated = invoiceService.update(id, toEntity(request, number), lines);
        return ResponseEntity.ok(InvoiceResponse.from(updated));
    }

    @PostMapping("/{id}/send")
    @PreAuthorize("hasAuthority('SCOPE_invoices:write') and hasAuthority('" + Permission.INVOICE_SEND + "')")
    public ResponseEntity<InvoiceResponse> send(@PathVariable UUID id) {
        return ResponseEntity.ok(InvoiceResponse.from(invoiceService.send(id)));
    }

    /** Records a payment on the invoice only (status SENT/OVERDUE -> PARTIAL -> PAID); posts no journal. */
    @PostMapping("/{id}/payments")
    @PreAuthorize("hasAuthority('SCOPE_invoices:write') and hasAuthority('" + Permission.INVOICE_MARK_PAID + "')")
    public ResponseEntity<InvoiceResponse> recordPayment(@PathVariable UUID id,
                                                         @Valid @RequestBody InvoicePaymentRequest request) {
        InvoicePayment payment = new InvoicePayment();
        payment.setPaymentDate(request.paymentDate());
        payment.setAmount(request.amount());
        if (request.pph23Withheld() != null) {
            payment.setPph23Withheld(request.pph23Withheld());
        }
        payment.setPaymentMethod(request.paymentMethod());
        payment.setReferenceNumber(request.referenceNumber());
        payment.setNotes(request.notes());
        invoiceService.recordPayment(id, payment);
        return ResponseEntity.status(HttpStatus.CREATED).body(InvoiceResponse.from(invoiceService.findById(id)));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('SCOPE_invoices:write') and hasAuthority('" + Permission.INVOICE_EDIT + "')")
    public ResponseEntity<InvoiceResponse> cancel(@PathVariable UUID id) {
        return ResponseEntity.ok(InvoiceResponse.from(invoiceService.cancel(id)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('SCOPE_invoices:write') and hasAuthority('" + Permission.INVOICE_EDIT + "')")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        invoiceService.delete(id);
        return ResponseEntity.noContent().build();
    }

    private Invoice toEntity(InvoiceRequest request, String invoiceNumber) {
        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber(invoiceNumber);
        invoice.setInvoiceDate(request.invoiceDate());
        invoice.setDueDate(request.dueDate());
        invoice.setAmount(request.amount());
        invoice.setNotes(request.notes());
        Client client = resolveClient(request);
        Client ref = new Client();
        ref.setId(client.getId());
        invoice.setClient(ref);
        return invoice;
    }

    private Client resolveClient(InvoiceRequest request) {
        if (request.clientId() != null) {
            return clientService.findById(request.clientId());
        }
        if (request.clientCode() != null && !request.clientCode().isBlank()) {
            return clientService.findByCode(request.clientCode());
        }
        throw new IllegalArgumentException("Klien wajib diisi (clientId atau clientCode)");
    }

    private static void validateAmount(InvoiceRequest request, List<InvoiceLine> lines) {
        if (lines.isEmpty() && request.amount() == null) {
            throw new IllegalArgumentException("Jumlah wajib diisi bila invoice tanpa baris");
        }
        if (lines.isEmpty() && request.amount().signum() < 0) {
            throw new IllegalArgumentException("Jumlah tidak boleh negatif");
        }
    }

    private List<InvoiceLine> buildLines(InvoiceRequest request) {
        List<InvoiceLine> lines = new ArrayList<>();
        if (request.lines() == null) {
            return lines;
        }
        for (InvoiceLineRequest req : request.lines()) {
            InvoiceLine line = new InvoiceLine();
            line.setDescription(req.description());
            line.setQuantity(req.quantity() != null ? req.quantity() : BigDecimal.ONE);
            line.setUnitPrice(req.unitPrice() != null ? req.unitPrice() : BigDecimal.ZERO);
            line.setTaxRate(req.taxRate());
            if (req.productId() != null) {
                line.setProduct(productService.findById(req.productId()).orElseThrow(
                        () -> new EntityNotFoundException("Produk tidak ditemukan: " + req.productId())));
            } else if (req.productCode() != null && !req.productCode().isBlank()) {
                line.setProduct(productService.findByCode(req.productCode()).orElseThrow(
                        () -> new EntityNotFoundException("Produk tidak ditemukan: " + req.productCode())));
            }
            line.calculateAmounts();
            lines.add(line);
        }
        return lines;
    }
}
