# Vendors API

Maintain vendor master data: contact, bank account, default expense account, and payee / withholding defaults. Mirrors the web UI at `/vendors` and calls the same `VendorService`, including its payee validation.

All endpoints require `Authorization: Bearer <token>`. Read endpoints need the `vendors:read` scope; write endpoints need `vendors:write`. The token user's role must also hold the operation's permission: create `VENDOR_CREATE`, update and activate `VENDOR_EDIT`, deactivate `VENDOR_DELETE` (see [Authentication](01-authentication.md#scopes-and-authorization)).

Base URL: `/api/vendors`

## Relation to other endpoints

- [`/api/withholding/payees`](10-withholding.md) already creates and updates vendors (`POST /payees`, `PUT /payees/{id}`) through the same `VendorService.create/update`, so the same rules apply (NPWP 15-16 digits, NIK 16 digits, treatment vs payee type, tax object code, country code for foreign payees, treaty rate). This API is the full vendor record (contact, bank, payment terms, default expense account) and adds list, get, activate and deactivate. A vendor created here with `payeeType` set shows up in `GET /api/withholding/payees`.
- `POST /api/bills` takes a `vendorName` and calls `findOrCreateByName`: a case-insensitive name match reuses the vendor created here (inactive vendors included); an unknown name auto-creates a minimal vendor with code `VND-nnnn`. Create the vendor here first when you need code, bank or tax data on it.
- NPWP and NIK are stored encrypted and returned masked (`npwpMasked`, `nikMasked`, last 4 characters), as in the withholding payee response.

## List Vendors

```http
GET /api/vendors?active=true&search=acme&page=0&size=20
```

| Param | Description |
|-------|-------------|
| `active` | `true` or `false`; omit for both |
| `search` | Case-insensitive match on code, name or contact person |
| `page`, `size` | Paging, defaults 0 and 20 (see [Pagination](07-pagination.md)) |

```json
{ "items": [ { "id": "…", "code": "VND-001", "name": "PT Acme", "active": true } ],
  "totalElements": 1, "totalPages": 1, "currentPage": 0, "pageSize": 20 }
```

## Get Vendor

```http
GET /api/vendors/{id}
```

Unknown id returns `404`.

## Create Vendor

```http
POST /api/vendors
Content-Type: application/json
```

```json
{
  "code": "VND-ACME",
  "name": "PT Acme Konsultan",
  "contactPerson": "Budi",
  "email": "ap@acme.example",
  "phone": "021-555",
  "address": "Jl. Merdeka 1, Jakarta",
  "notes": null,
  "npwp": "012345678901234",
  "nitku": null,
  "nik": null,
  "idType": "TIN",
  "payeeType": "BADAN",
  "defaultWithholding": "PPH_23",
  "defaultTaxObjectCode": "24-104-03",
  "countryCode": null,
  "foreignTin": null,
  "treatyRate": null,
  "dgtFormNumber": null,
  "dgtValidUntil": null,
  "defaultExpenseAccountCode": "5.1.09",
  "paymentTermDays": 30,
  "bankName": "BCA",
  "bankAccountNumber": "1234567890",
  "bankAccountName": "PT Acme Konsultan"
}
```

Required: `code`, `name`. `idType` defaults to `TIN`. `defaultExpenseAccountCode` is resolved by chart-of-accounts code. New vendors are active. Returns `201` with the vendor:

```json
{
  "id": "…", "code": "VND-ACME", "name": "PT Acme Konsultan",
  "npwpMasked": "****1234", "nikMasked": null, "hasTaxId": true,
  "payeeType": "BADAN", "defaultWithholding": "PPH_23", "defaultTaxObjectCode": "24-104-03",
  "defaultExpenseAccountId": "…", "defaultExpenseAccountCode": "5.1.09", "defaultExpenseAccountName": "Beban ATK",
  "paymentTermDays": 30, "bankName": "BCA", "active": true, "createdAt": "…"
}
```

Errors:

| Status | Cause |
|--------|-------|
| `400` | Missing `code`/`name`, field too long, bad email |
| `400` | Duplicate code (`Kode vendor sudah digunakan: …`) |
| `400` | Payee rules: NPWP not 15-16 digits, NIK not 16 digits, treatment without payee type, treatment not allowed for the payee type, tax object code not matching the treatment, foreign payee without 2-letter capital `countryCode`, `treatyRate` for non-foreign payee or outside 0-100 |
| `404` | `defaultExpenseAccountCode` not found |
| `403` | Missing `vendors:write` scope or `VENDOR_CREATE` permission |

## Update Vendor

```http
PUT /api/vendors/{id}
```

Same body as create. This is a full replace, as in the web form: optional fields left out are cleared, including `defaultExpenseAccountCode`, `payeeType` and `defaultWithholding`. Fetch the vendor first and send back the fields you keep. The code may change if it is unused. Returns `200` with the vendor. Needs `VENDOR_EDIT`.

## Activate / Deactivate

```http
POST /api/vendors/{id}/activate
POST /api/vendors/{id}/deactivate
```

Returns the vendor with the new `active` flag. Activate needs `VENDOR_EDIT`; deactivate needs `VENDOR_DELETE`. Vendors are never deleted.
