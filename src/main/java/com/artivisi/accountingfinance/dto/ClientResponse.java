package com.artivisi.accountingfinance.dto;

import com.artivisi.accountingfinance.entity.Client;

import java.time.LocalDateTime;
import java.util.UUID;

public record ClientResponse(
    UUID id,
    String code,
    String name,
    String contactPerson,
    String email,
    String phone,
    String address,
    String notes,
    String npwp,
    String nitku,
    String nik,
    String idType,
    boolean active,
    LocalDateTime createdAt
) {
    public static ClientResponse from(Client c) {
        return new ClientResponse(c.getId(), c.getCode(), c.getName(), c.getContactPerson(), c.getEmail(),
                c.getPhone(), c.getAddress(), c.getNotes(), c.getNpwp(), c.getNitku(), c.getNik(), c.getIdType(),
                c.isActive(), c.getCreatedAt());
    }
}
