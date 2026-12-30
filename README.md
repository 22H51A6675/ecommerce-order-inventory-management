# E-commerce Order and Inventory Management

A Spring Boot REST API for selling a single product per order. Customers place and cancel orders. Administrators manage inventory, monitor low stock and advance orders through delivery.

**Java 21 target · Spring Boot 4.2.1 · Spring Security · Spring Data JPA · Hibernate · MySQL**

[Setup and demo](docs/Setup.md) · [14 HTTP operations](docs/API.md) · [OpenAPI definition](src/main/resources/static/openapi.json) · [Integration tests](src/test/java/com/chandra/ecommerce/EcommerceApplicationTests.java)

## Run the tests

With a JDK 21 installation, run `./mvnw test` on Linux or macOS, or `.\mvnw.cmd test` on Windows. Maven downloads dependencies on the first run. Tests start an HTTP server on a random port with an isolated H2 database.

For MySQL, follow the [local setup](docs/Setup.md). On Windows with PowerShell scripts disabled, use the inline commands under “Upgrade from v2 on Windows” after creating the demo database. Open [Swagger UI](http://127.0.0.1:8080/docs.html) after starting the server. Use a demo account and keep credentials and bearer tokens private.

## How a request reaches MySQL

```mermaid
flowchart TD
    C[Swagger UI or HTTP client] --> S[Spring Security]
    S --> A[AuthController]
    S --> P[ProductController and CatalogController]
    S --> O[OrderController]
    A --> U[Accounts repository]
    P --> V[ProductService and CatalogService]
    O --> W[OrderService]
    V --> R[ProductRepository]
    W --> Q[OrderRepository and EntityManager]
    U --> D[(MySQL)]
    R --> D
    Q --> D
```

Public requests can read the catalogue. Registration creates customer accounts. Login checks a BCrypt hash and issues a 30-minute JWT. Product writes, low-stock reports and fulfilment updates require admin privileges. Customers can see and cancel only their own eligible orders.

## Inventory consistency

- **Checkout** locks the product row, checks available quantity, calculates the total from the stored price and saves the order in one transaction.
- **Cancellation** locks the order and refreshes the product under a write lock. Only placed or confirmed orders can restore stock. A repeat cancellation returns 409.
- **Product edits** require the current version. Stale updates return 409 so a later write cannot silently overwrite a newer price.
- **Retries** can still create duplicate orders when stock permits. Checkout has no idempotency key.

```mermaid
stateDiagram-v2
    [*] --> PLACED
    PLACED --> CONFIRMED
    CONFIRMED --> SHIPPED
    SHIPPED --> DELIVERED
    PLACED --> CANCELLED
    CONFIRMED --> CANCELLED
    CANCELLED --> [*]
    DELIVERED --> [*]
```

## Database relationships

```mermaid
erDiagram
    products ||--o{ orders : references
    shop_accounts o|..o{ orders : owns
    products {
        bigint product_id PK
        varchar name
        decimal price
        int quantity
        bigint version
    }
    orders {
        bigint order_id PK
        bigint product_id FK
        bigint owner_id
        int quantity
        decimal total_amount
        enum status
    }
    shop_accounts {
        bigint id PK
        varchar email UK
        varchar password_hash
        bit admin
    }
```

Each order references one product. The dashed account relationship is enforced by application logic. The nullable owner ID supports legacy orders, which only administrators can access. The order stores its original total, while its nested product shows current catalogue data.

## Reproduce the catalogue checks

With Laptop at 55000, Keyboard at 1800 and Mouse at 700, run these requests against the local server. Each result uses the same three-product dataset.

| GET path | Expected items in order |
|---|---|
| `/api/products/search?minPrice=500&maxPrice=2000&sort=price&direction=asc` | Mouse, Keyboard |
| `/api/products/search?sort=price&direction=desc&page=0&size=2` | Laptop, Keyboard |
| `/api/products/search?sort=price&direction=desc&page=1&size=2` | Mouse |

Pages start at zero. Both descending requests report three items across two pages. Ties on price use product ID as a secondary sort key.

## Test coverage and limits

Six integration tests cover checkout, ownership, cancellation, fulfilment rules, competing requests for the last unit, invalid input, catalogue queries and documentation assets. See the [test summary](test-summary.txt). The simultaneous order test runs on H2. Validate concurrency separately on MySQL before deployment.

This is a local backend demo. It has no payment processor, shopping cart or courier integration. The [deployment notes](docs/Setup.md#scope-and-deployment) describe configuration and production gaps.

## License

[MIT License](LICENSE)
