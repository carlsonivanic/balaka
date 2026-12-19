package com.artivisi.accountingfinance.controller.api;

import com.artivisi.accountingfinance.dto.ClientRequest;
import com.artivisi.accountingfinance.dto.ClientResponse;
import com.artivisi.accountingfinance.entity.Client;
import com.artivisi.accountingfinance.security.Permission;
import com.artivisi.accountingfinance.service.ClientService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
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

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/clients")
@Tag(name = "Clients", description = "Customer (client) management")
@RequiredArgsConstructor
public class ClientApiController {

    private final ClientService clientService;

    @GetMapping
    @PreAuthorize("hasAuthority('SCOPE_clients:read')")
    public ResponseEntity<Map<String, Object>> list(
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<Client> clients = clientService.findByFilters(active, search, PageRequest.of(page, size));
        return ResponseEntity.ok(Map.of(
                "items", clients.getContent().stream().map(ClientResponse::from).toList(),
                "totalElements", clients.getTotalElements(),
                "totalPages", clients.getTotalPages(),
                "currentPage", clients.getNumber(),
                "pageSize", clients.getSize()));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('SCOPE_clients:read')")
    public ResponseEntity<ClientResponse> get(@PathVariable UUID id) {
        return ResponseEntity.ok(ClientResponse.from(clientService.findById(id)));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('SCOPE_clients:write') and hasAuthority('" + Permission.CLIENT_CREATE + "')")
    public ResponseEntity<ClientResponse> create(@Valid @RequestBody ClientRequest request) {
        Client created = clientService.create(toEntity(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(ClientResponse.from(created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('SCOPE_clients:write') and hasAuthority('" + Permission.CLIENT_EDIT + "')")
    public ResponseEntity<ClientResponse> update(@PathVariable UUID id, @Valid @RequestBody ClientRequest request) {
        return ResponseEntity.ok(ClientResponse.from(clientService.update(id, toEntity(request))));
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasAuthority('SCOPE_clients:write') and hasAuthority('" + Permission.CLIENT_EDIT + "')")
    public ResponseEntity<ClientResponse> activate(@PathVariable UUID id) {
        clientService.activate(id);
        return ResponseEntity.ok(ClientResponse.from(clientService.findById(id)));
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasAuthority('SCOPE_clients:write') and hasAuthority('" + Permission.CLIENT_EDIT + "')")
    public ResponseEntity<ClientResponse> deactivate(@PathVariable UUID id) {
        clientService.deactivate(id);
        return ResponseEntity.ok(ClientResponse.from(clientService.findById(id)));
    }

    private static Client toEntity(ClientRequest request) {
        Client entity = new Client();
        BeanUtils.copyProperties(request, entity);
        // Like the web form: a missing idType keeps the entity default (TIN) on create.
        if (request.idType() == null) {
            entity.setIdType("TIN");
        }
        return entity;
    }
}
