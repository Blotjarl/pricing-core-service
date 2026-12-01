# Architecture

This document captures the Pricing Core Service's architecture as it's built out, as Mermaid diagrams. Sections below the data model are placeholders to be filled in as each part of the system takes shape.

## Data Model

Reflects decisions D1–D17 in [Marshalls_Design_Decisions.txt](Marshalls_Design_Decisions.txt). The SQL itself (Flyway migration) is being written separately.

```mermaid
erDiagram
    PRODUCTS ||--o{ PRICES : "has price history"
    STORES ||--o{ PRICES : "has price history"

    PRODUCTS {
        uuid id PK "UUIDv7, D8"
        varchar sku UK "business key, D12"
        varchar name
        numeric cost "current cost, D6"
        varchar status "ACTIVE or DISCONTINUED, D13"
        timestamptz created_at
    }

    STORES {
        uuid id PK "UUIDv7, D8"
        varchar store_number UK "business key, D12"
        varchar name
        varchar status "ACTIVE or DISCONTINUED, D13"
        timestamptz created_at
    }

    PRICES {
        uuid id PK "UUIDv7, D8"
        uuid product_id FK
        uuid store_id FK
        numeric price "money, never float"
        numeric cost_at_submission "snapshot from PRODUCTS.cost, D6"
        timestamptz effective_from "D9"
        timestamptz effective_to "nullable = open-ended, D9"
        varchar actor "enum: MERCHANT or MARKDOWN_JOB, D4/D10"
        timestamptz created_at "audit/record time"
    }
```

Constraints the diagram can't show directly:
- Composite index on `(product_id, store_id, effective_from)` for fast current-price and overlap lookups (D7).
- `UNIQUE (product_id, store_id, effective_from)` to block exact-duplicate submissions (D11).
- `CHECK (effective_to IS NULL OR effective_to > effective_from)`, `CHECK (price >= 0)`, `CHECK (cost_at_submission >= 0)`.
- Foreign keys use `ON DELETE RESTRICT` — a product/store with any price history can't be deleted, only deactivated via `status`.
- Mid-window inserts that don't reach as far as what they overlap are rejected for now, not auto-split (D16). "Current price" resolves to nothing once a window expires with nothing scheduled after it (D17).

## Service / API Architecture (TBD)
_To be filled in once the Spring Boot layers (controller → service → repository) take shape._

## Concurrency Flow (TBD)
_To be filled in to visualize the row-lock + advisory-lock sequence from D3 — the merchant/markdown-job race example._

## Deployment Architecture (TBD)
_To be filled in once containerization (Docker/compose) is in place._
