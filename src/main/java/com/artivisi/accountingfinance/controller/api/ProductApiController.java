package com.artivisi.accountingfinance.controller.api;

import com.artivisi.accountingfinance.dto.ProductCategoryRequest;
import com.artivisi.accountingfinance.dto.ProductCategoryResponse;
import com.artivisi.accountingfinance.dto.ProductRequest;
import com.artivisi.accountingfinance.dto.ProductResponse;
import com.artivisi.accountingfinance.entity.ChartOfAccount;
import com.artivisi.accountingfinance.entity.CostingMethod;
import com.artivisi.accountingfinance.entity.Product;
import com.artivisi.accountingfinance.entity.ProductCategory;
import com.artivisi.accountingfinance.repository.ChartOfAccountRepository;
import com.artivisi.accountingfinance.service.ProductCategoryService;
import com.artivisi.accountingfinance.service.ProductService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/products")
@Tag(name = "Products", description = "Product master and product categories for inventory")
@RequiredArgsConstructor
@Slf4j
public class ProductApiController {

    private final ProductService productService;
    private final ProductCategoryService categoryService;
    private final ChartOfAccountRepository chartOfAccountRepository;

    @GetMapping
    @PreAuthorize("hasAuthority('SCOPE_inventory:read')")
    public ResponseEntity<Map<String, Object>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<Product> products = productService.findByFilters(search, categoryId, active, PageRequest.of(page, size));
        return ResponseEntity.ok(Map.of(
                "items", products.getContent().stream().map(ProductResponse::from).toList(),
                "totalElements", products.getTotalElements(),
                "totalPages", products.getTotalPages(),
                "currentPage", products.getNumber(),
                "pageSize", products.getSize()));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('SCOPE_inventory:read')")
    public ResponseEntity<ProductResponse> get(@PathVariable UUID id) {
        return ResponseEntity.ok(ProductResponse.from(find(id)));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('SCOPE_inventory:write') and hasAuthority('PRODUCT_CREATE')")
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest request) {
        log.info("API: Create product code={}", request.code());
        Product created = productService.create(toEntity(request, null));
        return ResponseEntity.status(HttpStatus.CREATED).body(ProductResponse.from(created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('SCOPE_inventory:write') and hasAuthority('PRODUCT_EDIT')")
    public ResponseEntity<ProductResponse> update(@PathVariable UUID id, @Valid @RequestBody ProductRequest request) {
        Product existing = find(id);
        log.info("API: Update product id={}", id);
        return ResponseEntity.ok(ProductResponse.from(productService.update(id, toEntity(request, existing))));
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasAuthority('SCOPE_inventory:write') and hasAuthority('PRODUCT_EDIT')")
    public ResponseEntity<ProductResponse> activate(@PathVariable UUID id) {
        find(id);
        productService.activate(id);
        return ResponseEntity.ok(ProductResponse.from(find(id)));
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasAuthority('SCOPE_inventory:write') and hasAuthority('PRODUCT_EDIT')")
    public ResponseEntity<ProductResponse> deactivate(@PathVariable UUID id) {
        find(id);
        productService.deactivate(id);
        return ResponseEntity.ok(ProductResponse.from(find(id)));
    }

    @GetMapping("/categories")
    @PreAuthorize("hasAuthority('SCOPE_inventory:read')")
    public ResponseEntity<Map<String, Object>> listCategories(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<ProductCategory> categories = categoryService.findBySearch(search, PageRequest.of(page, size));
        return ResponseEntity.ok(Map.of(
                "items", categories.getContent().stream().map(ProductCategoryResponse::from).toList(),
                "totalElements", categories.getTotalElements(),
                "totalPages", categories.getTotalPages(),
                "currentPage", categories.getNumber(),
                "pageSize", categories.getSize()));
    }

    @PostMapping("/categories")
    @PreAuthorize("hasAuthority('SCOPE_inventory:write') and hasAuthority('PRODUCT_CREATE')")
    public ResponseEntity<ProductCategoryResponse> createCategory(@Valid @RequestBody ProductCategoryRequest request) {
        ProductCategory category = new ProductCategory();
        category.setCode(request.code());
        category.setName(request.name());
        category.setDescription(request.description());
        if (request.parentCode() != null && !request.parentCode().isBlank()) {
            category.setParent(categoryService.findByCode(request.parentCode()).orElseThrow(
                    () -> new EntityNotFoundException("Kategori induk tidak ditemukan: " + request.parentCode())));
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ProductCategoryResponse.from(categoryService.create(category)));
    }

    private Product find(UUID id) {
        return productService.findByIdWithDetails(id)
                .orElseThrow(() -> new EntityNotFoundException("Produk tidak ditemukan: " + id));
    }

    /** existing != null: update, where an omitted active flag keeps the current value. */
    private Product toEntity(ProductRequest r, Product existing) {
        Product p = new Product();
        p.setCode(r.code());
        p.setName(r.name());
        p.setDescription(r.description());
        p.setUnit(r.unit());
        p.setCostingMethod(r.costingMethod() != null ? r.costingMethod() : CostingMethod.WEIGHTED_AVERAGE);
        p.setTrackInventory(r.trackInventory() == null || r.trackInventory());
        p.setMinimumStock(r.minimumStock() != null ? r.minimumStock() : BigDecimal.ZERO);
        p.setSellingPrice(r.sellingPrice());
        p.setCategory(resolveCategory(r));
        p.setInventoryAccount(account(r.inventoryAccountCode()));
        p.setCogsAccount(account(r.cogsAccountCode()));
        p.setSalesAccount(account(r.salesAccountCode()));
        p.setActive(r.active() != null ? r.active() : existing == null || existing.isActive());
        return p;
    }

    private ProductCategory resolveCategory(ProductRequest r) {
        if (r.categoryId() != null) {
            return categoryService.findById(r.categoryId()).orElseThrow(
                    () -> new EntityNotFoundException("Kategori produk tidak ditemukan: " + r.categoryId()));
        }
        if (r.categoryCode() != null && !r.categoryCode().isBlank()) {
            return categoryService.findByCode(r.categoryCode()).orElseThrow(
                    () -> new EntityNotFoundException("Kategori produk tidak ditemukan: " + r.categoryCode()));
        }
        return null;
    }

    private ChartOfAccount account(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        return chartOfAccountRepository.findByAccountCode(code)
                .orElseThrow(() -> new EntityNotFoundException("Akun tidak ditemukan: " + code));
    }
}
