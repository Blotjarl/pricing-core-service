# Live Demo Runbook

A step-by-step script for seeding a known dataset and walking through the
API live. Run the "Seed the database" section once right before the demo,
then follow the curl walkthrough in order -- each step builds on data the
previous ones created or rely on.

## Seed the database

Pick whichever matches how you're running the app.

### Option A: local dev Postgres (running the app via `mvnw`)

```powershell
psql.exe -h localhost -U pricing_app -d pricing_core -f src/main/scripts/seed.sql
```

(Enter the `pricing_app` password when prompted -- the same one in
`application.yaml`'s `DB_PASSWORD` fallback, unless you've overridden it.)

### Option B: the Dockerized stack (`docker compose up`)

```powershell
docker compose cp src/main/scripts/seed.sql db:/seed.sql
docker compose exec db psql -U pricing_app -d pricing_core -f /seed.sql
```

### Either way, confirm it worked

```powershell
curl.exe -s "http://localhost:8080/api/v1/prices/history" | python -m json.tool
```

You should see 4 rows: one expired, one future-scheduled, and two currently
active (one submitted by `MERCHANT`, one by `MARKDOWN_JOB`).

If you need to start over with a clean slate (e.g. you've already run the
seed script once and want to re-run it), the prices/products/stores tables
need to be emptied first -- re-running `seed.sql` as-is will fail on the
unique `sku`/`store_number` constraints, not silently duplicate rows.

## Curl walkthrough

### 1. Show the current price for a specific product+store

```powershell
curl.exe -s -w "`nStatus: %{http_code}`n" "http://localhost:8080/api/v1/prices/current?sku=ABC123&storeNumber=001"
```
Returns the `6.00` row -- the expired `5.00` and future `7.00` rows for the
same product+store are correctly excluded.

### 2. Show the full price history for that same product+store

```powershell
curl.exe -s -w "`nStatus: %{http_code}`n" "http://localhost:8080/api/v1/prices/history?sku=ABC123&storeNumber=001"
```
All three ABC123/001 rows come back this time -- history isn't time-filtered.
**Copy the `priceId` of the future-scheduled `7.00` row from this output --
you'll need it in step 6.**

### 3. Look up the price at a specific point in the past

The expired row's window is relative to whenever you seeded (60-30 days
ago), so compute a timestamp inside it rather than hardcoding a date:

```powershell
$searchTime = (Get-Date).ToUniversalTime().AddDays(-45).ToString("yyyy-MM-ddTHH:mm:ssZ")
curl.exe -s -w "`nStatus: %{http_code}`n" "http://localhost:8080/api/v1/prices/time?searchTime=$searchTime&sku=ABC123&storeNumber=001"
```
Returns the `5.00` row -- the one that was actually active 45 days ago.

### 4. Show every currently active price, unfiltered

```powershell
curl.exe -s -w "`nStatus: %{http_code}`n" "http://localhost:8080/api/v1/prices/current"
```
Both active rows come back: ABC123/001 at `6.00` and XYZ999/002 at `4.00`.

### 5. Change a currently active price

```powershell
curl.exe -s -w "`nStatus: %{http_code}`n" -X POST "http://localhost:8080/api/v1/prices/pricechange?sku=XYZ999&storeNumber=002&price=4.50"
```
XYZ999/002 moves from `4.00` to `4.50` in place -- same `priceId`, not a new
row. Re-run step 4 afterward to show the change actually stuck.

### 6. Delete the future-scheduled price

```powershell
curl.exe -s -w "`nStatus: %{http_code}`n" -X DELETE "http://localhost:8080/api/v1/prices?priceId=<paste the priceId from step 2>"
```
`204 No Content` -- a scheduled-but-not-yet-active price can be removed
outright (D42). Re-running step 2 afterward shows only 2 rows left for
ABC123/001.

### 7. Try to delete something that's already expired (shows the guard rail)

```powershell
curl.exe -s -w "`nStatus: %{http_code}`n" -X DELETE "http://localhost:8080/api/v1/prices?priceId=<paste the priceId of the 5.00 expired row from step 2>"
```
`409 Conflict` with a clean error message -- expired prices are historical
record and can't be deleted outright, by design (D42).

### 8. Show a clean 404 for an unknown product

```powershell
curl.exe -s -w "`nStatus: %{http_code}`n" "http://localhost:8080/api/v1/prices/current?sku=DOESNOTEXIST"
```
`404` with `{"message": "Could not find Id with SKU"}` -- demonstrates the
global error handling (D39) rather than a raw stack trace or a generic 500.
