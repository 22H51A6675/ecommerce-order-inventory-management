# API reference

## HTTP contract

Paths below start with /api. Send application/json for bodies. Use Authorization: Bearer TOKEN for protected requests. Tokens expire in 30 minutes. Role changes take effect on new tokens. Existing tokens stay valid until expiry or key rotation.

| Method and path | Access | Input and success |
|---|---|---|
| POST /auth/register | Public | email, password. 201 |
| POST /auth/login | Public | email, password. 200 with token, role, expiresIn |
| GET /products or /products/{id} | Public | 200 list or single product |
| POST /products | Admin | name, price, quantity. 201 |
| PUT /products/{id} | Admin | same fields plus current version. 200 |
| DELETE /products/{id} | Admin | 204 if unreferenced |
| POST /orders | Signed in | productId, quantity. 201 |
| GET /orders or /orders/{id} | Owner or admin | 200. Customers see their own only |
| PUT /orders/{id}/cancel | Owner or admin | 200 from PLACED or CONFIRMED |
| PATCH /orders/{id}/status | Admin | status field. 200 for the next state only |

Fulfilment follows PLACED → CONFIRMED → SHIPPED → DELIVERED. Cancellation is separate so that inventory is restored once. Order total is stored at purchase, while the nested product reflects current data. Invalid inputs return 400, missing authentication 401, forbidden writes 403, absent or inaccessible orders 404, and business conflicts 409.

Product edits use optimistic version checks. Order placement locks the product row during the transaction. Cancellation locks the order and refreshes the product with a write lock. These controls protect stock but do not deduplicate identical checkouts. Do not retry POST automatically.

## Catalogue and inventory

Open http://127.0.0.1:8080/docs.html for local Swagger UI. The OpenAPI document at /openapi.json is maintained manually. Login via POST /api/auth/login, then enter only the returned token in Authorize. Try it out sends real requests to this database.

- GET /api/products still returns the original array.
- GET /api/products/search supports a case-insensitive name substring, inclusive minPrice and maxPrice, sort (productId, name, price or quantity), and direction (asc or desc). Default ordering is productId ascending.
- GET /api/products/low-stock is an admin report, ordered by quantity ascending. It includes quantities at or below threshold (default 5). It does not send alerts.
- Both new endpoints use page (zero-based, default 0) and size (1–100, default 20). Responses contain items, page, size, totalItems and totalPages.

In a second PowerShell terminal try these read-only checks.

```powershell
curl.exe -i "http://127.0.0.1:8080/api/products/search?minPrice=700&maxPrice=1800&sort=price&direction=desc&page=0&size=2"
curl.exe -i "http://127.0.0.1:8080/api/products/low-stock?threshold=10"
```

The second request should return 401. Repeat it in Swagger UI after authorizing as admin.
