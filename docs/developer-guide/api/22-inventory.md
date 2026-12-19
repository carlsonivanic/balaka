# Products & Inventory API

Manage the product master and record inventory purchases, sales and adjustments. Each movement updates the stock balance (FIFO layers or weighted average, per product) and creates a DRAFT journal transaction from the inventory journal templates ("Pembelian Persediaan", "Penjualan Persediaan", "Penyesuaian Persediaan Masuk/Keluar"), so those templates must exist in the company's seed data. Review and post the drafts via the [transactions API](01-authentication.md).

All endpoints require `Authorization: Bearer <token>`. Read endpoints need the `inventory:read` scope; write endpoints need `inventory:write`. The token user's role must also hold the operation's permission: create product/category `PRODUCT_CREATE`, update/activate/deactivate `PRODUCT_EDIT`, purchase `INVENTORY_PURCHASE`, sale `INVENTORY_SALE`, adjustment `INVENTORY_ADJUST` (see [Authentication](01-authentication.md#scopes-and-authorization)).

List endpoints return `{items, totalElements, totalPages, currentPage, pageSize}` (`page` zero-based, `size` default 20).

## Products — `/api/products`

| Method | Path | Notes |
|--------|------|-------|
| GET | `/api/products?search=&categoryId=&active=&page=&size=` | Paged list |
| GET | `/api/products/{id}` | Detail |
| POST | `/api/products` | Create, `201` |
| PUT | `/api/products/{id}` | Full replace (omitted account/category fields are cleared; omitted `active` keeps the current value) |
| POST | `/api/products/{id}/activate`, `/deactivate` | Returns the product |
| GET | `/api/products/categories?search=` | Paged categories |
| POST | `/api/products/categories` | `{code, name, description, parentCode}`, `201` |

```json
{
  "code": "KOPI-ARABIKA",
  "name": "Kopi Arabika 1kg",
  "description": "Biji kopi",
  "unit": "kg",
  "categoryCode": "BB",
  "costingMethod": "FIFO",
  "trackInventory": true,
  "minimumStock": 5,
  "sellingPrice": 150000,
  "inventoryAccountCode": "1.1.20",
  "cogsAccountCode": "5.1.01",
  "salesAccountCode": "4.1.01"
}
```

The category is given as `categoryId` or `categoryCode`. Accounts are resolved by code. `costingMethod` is `FIFO` or `WEIGHTED_AVERAGE` (default); `trackInventory` defaults to `true`, `minimumStock` to `0`.

Errors: duplicate product code `400`; unknown account or category `404`; blank `code`/`name`/`unit` `400`.

## Movements — `/api/inventory`

Identify the product with `productId` or `productCode`. `date` defaults to today.

```http
POST /api/inventory/purchases
{"productCode": "KOPI-ARABIKA", "date": "2026-03-01", "quantity": 10, "unitCost": 100000, "referenceNumber": "PO-1", "notes": "..."}

POST /api/inventory/sales
{"productCode": "KOPI-ARABIKA", "date": "2026-03-10", "quantity": 12, "unitPrice": 150000}

POST /api/inventory/adjustments
{"productCode": "KOPI-ARABIKA", "direction": "OUT", "quantity": 1, "notes": "Rusak"}
```

- Purchases require `unitCost`. Sales compute COGS from the product's costing method (FIFO: 10 x 100,000 + 2 x 120,000 = 1,240,000).
- Adjustments require `direction` (`IN` or `OUT`) and `notes` (the reason); `IN` also requires `unitCost`.
- Selling or adjusting out more than the stock on hand is `400` ("Stok tidak mencukupi").

All return `201` with the transaction:

```json
{
  "id": "…", "productId": "…", "productCode": "KOPI-ARABIKA", "productName": "…",
  "transactionType": "SALE", "transactionDate": "2026-03-10",
  "quantity": 12, "unitCost": 103333.3333, "totalCost": 1240000.00, "unitPrice": 150000,
  "referenceNumber": null, "notes": null,
  "balanceAfter": 3, "totalCostAfter": 360000.00, "createdBy": "admin",
  "journalTransactionId": "…", "journalTransactionNumber": "…", "journalStatus": "DRAFT"
}
```

## Reads

| Path | Description |
|------|-------------|
| `GET /api/inventory/transactions?productId=&transactionType=&startDate=&endDate=&page=&size=` | Paged movements. `transactionType`: `PURCHASE`, `SALE`, `ADJUSTMENT_IN`, `ADJUSTMENT_OUT`, `PRODUCTION_IN`, `PRODUCTION_OUT` |
| `GET /api/inventory/transactions/{id}` | One movement incl. the linked journal id, number and status |
| `GET /api/inventory/balances?search=&categoryId=` | Paged balances: `quantity`, `averageCost`, `totalValue`, `belowMinimum`; plus `totalInventoryValue` for all products |
| `GET /api/inventory/products/{productId}/fifo-layers` | `layerDate`, `originalQuantity`, `remainingQuantity`, `unitCost`, `fullyConsumed` |
