# Pricing Core Service — Requirements (Plain English)

## What the system does
A backend service that stores and serves product prices across multiple stores, keeps a full history of price changes over time, and enforces business rules so bad or conflicting price data can't get written. Modeled on the kind of "pricing core service" a large retailer runs as the shared source of truth that checkout, e-commerce, and merchant tools all read from.

## Core Features

1. Store a price for a product at a specific store, with a defined time window (when it starts being active, and optionally when it stops).
2. Retrieve the *current* price for a product at a store ("what does this cost right now").
3. Retrieve the *price history* for a product at a store ("what has this cost over time, and when did it change").
4. Retrieve the price that was/will be active at a specific point in time — not just "now" (e.g., "what was the price last Tuesday" or "what will it be next Friday").
5. Schedule a future price change (submit a price with a start date in the future) without disrupting the currently active price until that date arrives.
6. When a new price's start date falls inside an existing active-or-future price window and reaches at least as far as that window (open-ended or beyond), automatically close out ("truncate") the old record's end date to match — rather than rejecting the request — *unless* doing so would require altering an already-historical (closed) record, which instead requires a separate, explicit correction path. If the new submission would end *before* the window it overlaps (leaving a gap the original was still meant to cover), it's rejected for now rather than automatically split — see Future Enhancements.
7. Reject price submissions that violate business rules:
   - Price falls below the product's cost / minimum margin threshold.
   - Price change magnitude is implausibly large (e.g., a huge % swing) without an explicit override flag.
   - The submission would create a conflict that can't be auto-resolved by truncation (e.g., it would rewrite history).
8. Record who/what submitted every price change (actor/source) and when it was submitted — separately from when the price takes effect.
9. Return clear, consistent error responses when a submission is rejected, including the specific reason.
10. Support multiple stores independently — the same product can have a different price, schedule, and history at each store.
11. Provide a way to seed/simulate submissions from multiple types of actors (e.g., a markdown job, a merchant override) to realistically exercise the rules above.
12. Allow a product or store to be marked inactive/discontinued (a status flag) rather than deleted — price history is preserved regardless, and deleting a product/store with any price history is blocked outright (D13).
13. *(Stretch)* A simple read-only frontend to browse current prices, price history, and scheduled future prices for a product/store, and possibly basic analysis (e.g., how often a product's price changes, average markdown depth).

## Explicitly out of scope for week one
- Real authentication/authorization (actors are self-reported identifiers for now, not verified logins).
- Real integration with POS, e-commerce, or vendor systems (simulated via scripts/seed data instead).
- Deployment to actual cloud infrastructure (local Docker only, if time allows).
- Full bitemporal history / corrections-of-corrections tracking (only effective time + basic audit timestamps).
- Channel-specific pricing (online vs. in-store) -- one price per product+store, no channel dimension.
- Creating or managing products/stores via the API -- seed-script only for now (D30).

## Future enhancements (not week one, but designed to accommodate)
- **Mid-window split with auto-resume**: allow a price submitted inside an existing window (e.g. days 3–7 inside an existing 1–10 window) to split the original record into pieces and automatically resume the original price afterward, instead of being rejected outright. (D16)
- **Stale-price flagging**: when a scheduled price's end date passes with nothing new scheduled, return the last known price with a staleness flag/warning instead of resolving to no current price at all. (D17)
- **Migration/runtime role split**: separate a migration role that owns the tables and runs Flyway from a narrower runtime role with only SELECT/INSERT/UPDATE/DELETE and no ability to alter or drop anything, rather than one role doing both. (D19)
- **Admin role for product/store management**: a new actor/role that can create and manage products/stores directly via the API, rather than only through the seed script -- a natural, well-scoped stretch goal if time allows. (D30)

## Testing plan (scoped for later, once the Spring app exists)

Manual verification of the schema itself (constraints, uniqueness, enum validation) is done and logged as comments at the bottom of `V1__init_schema.sql` and in `AIUsage.txt`. The following is deferred until there's actual application code to test:

**Unit tests (business logic in isolation)**
- Supersede/truncate logic (D2): a new price starting mid-window correctly truncates the existing active/future record's `effective_to`.
- Mid-window rejection (D16): a submission that doesn't reach as far as what it overlaps is rejected, not silently truncated.
- Margin-floor validation: a price below the product's current cost is rejected.
- Magnitude-change validation: an implausibly large price swing without an explicit override flag is rejected.
- "Current price" resolution: returns the correct row for a given point in time; returns nothing once a window has expired with nothing scheduled after it (D17), not the last known price.

**Integration tests (against a real test database, e.g. via Testcontainers)**
- Full submit-a-price flow through the actual API, verifying the row lands correctly.
- **Concurrency test** — the most valuable one to get right: fire two near-simultaneous submissions for the same product+store from separate threads and confirm the row-lock + advisory-lock logic (D3) prevents the overlap/corruption race described early in this project, rather than just asserting it "should" work.
- Confirm `ON DELETE RESTRICT` is respected through the app's own deactivate flow (status flag), not just via raw SQL.
- Confirm the partial unique index (D20) holds even when going through the app's supersede logic, as a final defense-in-depth check.

**API/contract tests**
- Error response shape is consistent across all rejection reasons (requirement 9).
- Versioned path (`/api/v1/...`) behaves as expected.

**Seed script tests**
- The seed/demo script correctly simulates both starting actors (merchant override, markdown job) submitting realistic, distinguishable data (requirement 11).

## Design principles carried throughout
- Config is externalized (no hardcoded hosts/credentials) so Docker/cloud deployment later is a config change, not a rewrite.
- The service is stateless, so scaling later means "add more instances," not "redesign."
- Schema changes are managed through versioned migrations (Flyway) from day one.
- The API is versioned (`/api/v1/...`) so the contract can evolve without breaking existing callers.
