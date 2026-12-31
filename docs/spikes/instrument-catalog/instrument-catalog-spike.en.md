# Spike: Instrument catalog and Portfolio asset creation

Spanish version: [instrument-catalog-spike.es.md](instrument-catalog-spike.es.md).

[Flow diagram](../../diagrams/instrument-catalog/instrument-catalog.en.md).

**Status:** functional design agreed. Import adaptation is defined here and will follow individual asset creation.

## Goal and scope

Replace manual name and symbol entry in the usual asset creation flow with instrument search and selection. The catalog identifies instruments; it does not supply prices, history, or valuation. For crypto, look up the coin (`BTC`), not a pair (`BTC/EUR`). This spike follows up on the [instrument selection finding](../frontend-findings/frontend-findings.en.md).

## Current system

- `CreateAssetForm` asks for name, symbol, type, currency, quantity, and average price. `AssetServiceImpl.create()` accepts `AssetCreateRequestDto`, checks ownership, capacity, and name/symbol conflicts, and delegates persistence to `AssetCreateHelper`. It does not resolve a reference instrument.
- `TwelveDataApiClient` and `FrankfurterApiClient` already exist in Market Data Service (MDS); the latter calls `/v2/rates`. Catalog reads do not need a new HTTP client for either source.
- `market_symbols` tracks active symbols for pricing; it is not a general catalog. Portfolio, events, and price reads currently use symbols. Selecting an exchange in the catalog does not change price identity downstream.

## Catalog in Market Data Service

| Source | Endpoint | Initial scope |
| --- | --- | --- |
| Twelve Data | [`/stocks` and `/etfs`](https://twelvedata.com/docs/asset-catalogs) | Stocks and ETFs. Map only recognized types: `/stocks` also returns other instruments. |
| Frankfurter | [`/v2/currencies`](https://frankfurter.dev/) | `type=crypto` entries, with code and name. Do not generate pairs or treat the coin code as its own quote currency. |
| OpenFIGI | [`POST /v3/search`](https://www.openfigi.com/api/documentation) | Explicit search when local results are missing or none is suitable. Persist only a confirmed selection verified by the backend. |

- Use a separate PostgreSQL table, not `market_symbols`. Minimal fields: local ID, `source`, source key, symbol, name, and type; keep exchange/MIC and quote currency when known. A FIGI is an identity returned by OpenFIGI, not proof of price coverage or a MIC. Do not infer currency from the exchange or the portfolio.
- Ingest by source and source key: Frankfurter code, OpenFIGI FIGI, and Twelve Data symbol plus market unless a more reliable row identifier is confirmed. Distinguish listings with the same ticker and do not merge sources by ticker. Do not overwrite another row when identity is ambiguous. Deduplicate listings shared by `/stocks` and `/etfs` by listing identity, not download endpoint.
- Make initial loading repeatable and periodic refresh configurable (roughly every two weeks). Upsert without changing local IDs; a partial or failed fetch must not replace or empty the catalog. No automatic deletion initially. If retirement is added, scope it to the source and coverage of a complete, successful load; do not delete confirmed records from other sources.
- Normal search reads only the database and returns a bounded number of matches by name or symbol. OpenFIGI is an explicit “Search outside the catalog” action, not a call on every keystroke. MDS verifies the external reference before storing it; it does not accept arbitrary browser-provided ticker/name data as OpenFIGI data.
- Twelve Data is the chosen development source. Before opening the application to third parties, check rights to store and display the catalog, as well as plan coverage and quotas. Verify applicable terms for each source, not just endpoint access.

## Search and selection

The agreed flow is **frontend → BFF → Portfolio → MDS**. Neither the frontend nor the BFF calls MDS directly. Portfolio exposes two authenticated reads without a `portfolioId`: a bounded, debounced database search by name or symbol and a separate read for the “Search OpenFIGI” button when local matches are unsuitable. OpenFIGI is not an automatic fallback. Portfolio reuses `MarketDataClient`; the BFF uses `PortfolioClient`.

Search does not write. Selecting an OpenFIGI result triggers a separate operation along the same path: MDS verifies the reference, stores or reuses the record by source and source key, and returns its local ID. From that point the flow is the same as for a local result. If the user cancels the form, the instrument stays in the catalog, but no asset is created.

## Portfolio changes

- **Individual `POST`:** replace the current contract directly. It accepts `instrumentId`, quantity, average price, and **the currency the user chose** for that average price. Catalog currency, if available, is informational. Portfolio checks ownership, resolves the ID in MDS, and takes name, symbol, and type from the catalog rather than accepting free text for those fields. If no instrument is found in either source, the asset is not created.
- **Individual `PATCH`:** remove name and symbol from the request. It cannot replace the instrument or change its type; it only edits position data. Correcting a mistaken selection is out of scope.
- Switch the individual contracts together across BFF, Portfolio, clients, and frontend, without temporary compatibility or a manual creation fallback. **The batch keeps its current contract**: it currently uses `AssetCreateRequestDto` per row, so decouple it from the new individual contract if needed without changing its payload or behavior.
- Portfolio retains ownership, capacity, duplicate, and position value checks. Resolve through MDS before opening the write transaction while retaining create-time persistence guarantees. Store the resolved data in the position; decide during technical design whether to also store the catalog reference on `AssetEntity`. Do not link existing assets by ticker or rewrite positions on catalog refresh.
- **Out of scope:** supporting multiple positions with the same symbol, redefining market identity, or changing prices, history, valuation, events, or current Portfolio uniqueness. Distinguishing records during ingestion protects the catalog; it does not add that support to Portfolio. Catalog presence of `BTC` or any other symbol does not promise price coverage.

## Import: decision for a later delivery

Today `AssetServiceImpl.importAssets()` returns extracted candidates and saves the preview in Redis; batch `CREATE` persists the submitted rows, and `DISCARD` removes the preview. This stays unchanged in the first delivery.

1. Search the catalog by extracted symbol or name and **preselect the best available match even if approximate**. Prefer an exact symbol match to a name match, show the selection, and distinguish approximate matches. Leave a row unselected if there is no match.
2. The user can change the suggestion with the same picker as individual creation. OpenFIGI remains an explicit action, not an automatic request per row. If the user selects an external result, first store it in the catalog and then use its local ID.
3. Preselection does not create assets. On confirmation, the batch submits the chosen rows with their instrument IDs and position data; Portfolio re-resolves the IDs and applies its creation rules. The final batch format and whether confirmation closes the whole preview or lets the user continue reviewing other rows are deferred to that delivery. The preview recovery defects in the [BFF spike](../gateway-bff/gateway-bff-spike.en.md) remain separate.

## Delivery and checks

1. **MDS:** table, ingestion from the three catalog endpoints, and local search. Test repeat runs, partial failures, type mapping, and crypto without pairs.
2. **Portfolio/BFF/frontend:** authenticated search, OpenFIGI selection, and individual creation by ID. Test that search does not write, repeated selections do not duplicate, refreshes do not delete results from other sources, the submitted currency is used, and `PATCH` cannot change the instrument. Cover ownership, unknown IDs, and compatibility with the current batch.
3. **Import (later):** exact or approximate preselection, unmatched rows, changes through the picker, and asset creation only upon confirmation.
