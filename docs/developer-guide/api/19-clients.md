# Clients API

Manage customers (clients) that invoices are billed to. Mirrors the web UI at `/clients`.

All endpoints require `Authorization: Bearer <token>`. Read endpoints need the `clients:read` scope; write endpoints need `clients:write`. The token user's role must also hold the operation's permission: create `CLIENT_CREATE`, update/activate/deactivate `CLIENT_EDIT` (see [Authentication](01-authentication.md#scopes-and-authorization)).

Base URL: `/api/clients`

## Client object

```json
{
  "id": "…",
  "code": "CL-001",
  "name": "PT Pelanggan",
  "contactPerson": "Budi",
  "email": "budi@example.com",
  "phone": "0812345",
  "address": "Jl. Merdeka 1",
  "notes": null,
  "npwp": "1234567890123456",
  "nitku": null,
  "nik": "3171000000000001",
  "idType": "TIN",
  "active": true,
  "createdAt": "2026-01-01T10:00:00"
}
```

Tax identity fields (`npwp`, `nitku`, `nik`, `idType`) are returned in clear text, exactly as the web detail page shows them.

## List

```http
GET /api/clients?active=true&search=pelanggan&page=0&size=20
```

`active` and `search` (matches code or name) are optional. Response follows the standard [pagination](07-pagination.md) shape: `items`, `totalElements`, `totalPages`, `currentPage`, `pageSize`.

## Get

```http
GET /api/clients/{id}
```

`404 NOT_FOUND` for an unknown id.

## Create

```http
POST /api/clients
```

```json
{
  "code": "CL-001",
  "name": "PT Pelanggan",
  "contactPerson": "Budi",
  "email": "budi@example.com",
  "phone": "0812345",
  "address": "Jl. Merdeka 1",
  "notes": "",
  "npwp": "1234567890123456",
  "nitku": "",
  "nik": "",
  "idType": "TIN"
}
```

Required: `code` (max 50), `name` (max 255). `npwp` must be `XX.XXX.XXX.X-XXX.XXX` or 16 digits. `idType` defaults to `TIN`. Returns `201` with the client; new clients are active.

| Status | Cause |
|--------|-------|
| 400 `VALIDATION_ERROR` | Field constraint failed; `fieldErrors` names each field |
| 400 `INVALID_REQUEST` | Duplicate `code` |

## Update

```http
PUT /api/clients/{id}
```

Same body as create. All fields are replaced (omitted optional fields become empty), as the web edit form does. A `code` already used by another client returns `400 INVALID_REQUEST`.

## Activate / deactivate

```http
POST /api/clients/{id}/activate
POST /api/clients/{id}/deactivate
```

Return the updated client. Inactive clients are hidden from client pickers but keep their invoices.
