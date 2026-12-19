# Invoices API

Create customer invoices, send them (which creates revenue-recognition DRAFT transactions), and track payments. Mirrors the web UI at `/invoices`.

All endpoints require `Authorization: Bearer <token>`. Read endpoints need the `invoices:read` scope; write endpoints need `invoices:write`. The token user's role must also hold the operation's permission: create `INVOICE_CREATE`; update, cancel, delete `INVOICE_EDIT`; send `INVOICE_SEND`; record payment `INVOICE_MARK_PAID` (see [Authentication](01-authentication.md#scopes-and-authorization)).

Base URL: `/api/invoices`. Identify invoices by `id` (UUID).

## Status flow

```
DRAFT --send--> SENT --payment--> PARTIAL --payment--> PAID
  |               |                  |
  +----- cancel --+------------------+   (PAID cannot be cancelled)
```

`OVERDUE` is set by the daily overdue job; payments are accepted on `SENT`, `OVERDUE` and `PARTIAL`. Only `DRAFT` invoices can be edited; only `DRAFT` or `CANCELLED` invoices can be deleted. Violations return `409 CONFLICT` with the service message.

## Invoice object

```json
{
  "id": "…",
  "invoiceNumber": "INV-202601-0001",
  "clientId": "…", "clientCode": "CL-001", "clientName": "PT Pelanggan",
  "invoiceDate": "2026-03-01", "dueDate": "2026-03-31",
  "amount": 2500000.00, "taxAmount": 220000.00, "totalAmount": 2720000.00,
  "paidAmount": 1000000.00, "balanceDue": 1720000.00,
  "status": "PARTIAL",
  "notes": null, "sentAt": "…", "paidAt": null, "createdAt": "…",
  "lines": [
    { "id": "…", "description": "Konsultasi", "quantity": 2, "unitPrice": 1000000, "taxRate": 11,
      "taxAmount": 220000, "amount": 2000000, "productId": "…", "productCode": "SVC-1" }
  ],
  "payments": [
    { "id": "…", "paymentDate": "2026-03-10", "amount": 1000000, "pph23Withheld": 0,
      "cashAmount": 1000000, "paymentMethod": "TRANSFER", "referenceNumber": "TRX-1", "notes": "DP" }
  ]
}
```

## List

```http
GET /api/invoices?status=SENT&clientId=…&page=0&size=20
```

`status` (case-insensitive: DRAFT, SENT, PARTIAL, PAID, OVERDUE, CANCELLED) and `clientId` are optional. Newest invoice date first. Standard [pagination](07-pagination.md) shape.

## Get

```http
GET /api/invoices/{id}
```

Includes `lines` and `payments`.

## Create

```http
POST /api/invoices
```

```json
{
  "clientCode": "CL-001",
  "invoiceDate": "2026-03-01",
  "dueDate": "2026-03-31",
  "notes": "Maret",
  "lines": [
    { "description": "Konsultasi", "quantity": 2, "unitPrice": 1000000, "taxRate": 11, "productCode": "SVC-1" },
    { "description": "Setup", "unitPrice": 500000, "productId": "…" }
  ]
}
```

- Client: `clientId` or `clientCode` (one required).
- `invoiceNumber` is optional; when blank the service generates `INV-yyyyMM-nnnn`. A duplicate number returns `400`.
- Lines are built as the web form does: `quantity` defaults to 1, `unitPrice` to 0, line amount and tax come from `quantity x unitPrice` and `taxRate` (percent). Product by `productId` or `productCode`; an unknown product is `404`.
- `lines` may be omitted when `amount` is given (a header-only invoice). Without lines the invoice cannot be sent.
- Returns `201` with status `DRAFT`.

## Update (draft only)

```http
PUT /api/invoices/{id}
```

Same body as create. Lines are replaced wholesale. A blank `invoiceNumber` keeps the current number. The project link is not exposed by this API; updating clears any project set in the web UI. Non-draft invoices return `409`.

## Send

```http
POST /api/invoices/{id}/send
```

Moves `DRAFT` to `SENT` and creates one DRAFT revenue-recognition transaction ("Pengakuan Pendapatan Invoice") per distinct product sales account, with `sourceDocumentType` `INVOICE` and `sourceDocumentId` = the invoice id (Dr Piutang, Cr Pendapatan, Cr PPN Keluaran). Approve/post the drafts via the [transactions API](03-transactions.md).

Requirements, otherwise `409` and the invoice stays `DRAFT`:

- Company settings define the receivable account (Piutang Usaha) and output-tax account (PPN Keluaran).
- Every line has a product, and every product has a sales account.

## Record payment

```http
POST /api/invoices/{id}/payments
```

```json
{
  "paymentDate": "2026-03-10",
  "amount": 1000000,
  "paymentMethod": "TRANSFER",
  "pph23Withheld": 0,
  "referenceNumber": "TRX-1",
  "notes": "DP"
}
```

`paymentMethod`: TRANSFER, CASH, CHECK, CREDIT_CARD, EWALLET, OTHER. `pph23Withheld` (optional) is the part of `amount` the customer withheld as PPh 23, between 0 and `amount`. Returns `201` with the updated invoice: `PARTIAL` while the total paid is below the invoice total, `PAID` when it equals it. A total above the invoice total returns `400 INVALID_REQUEST`. Only `SENT`, `OVERDUE` and `PARTIAL` invoices accept payments (`409` otherwise).

**Recording a payment updates the invoice status and payment list only. It does not post a cash-receipt journal.** The web flow is the same: the invoice "pay" button redirects to the transaction form with the "Terima Pelunasan Piutang" template, and the journal is posted separately. Over the API, post the receipt through `/api/transactions` ([Transactions API](03-transactions.md)) in addition to recording the payment here.

## Cancel

```http
POST /api/invoices/{id}/cancel
```

Sets `CANCELLED`. A `PAID` invoice returns `409`. Cancelling does not void transactions created by `send`; void or delete them separately.

## Delete

```http
DELETE /api/invoices/{id}
```

`204` for `DRAFT` or `CANCELLED` invoices, `409` otherwise.
