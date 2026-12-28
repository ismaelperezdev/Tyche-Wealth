# Frontend: observed findings and defects

Spanish version: [frontend-findings.es.md](frontend-findings.es.md).

## Purpose and scope

An accumulating record of frontend defects, inconsistencies, and UX/architecture risks, together with possible solution directions and open questions. Each finding can be investigated and decided independently; documenting a proposal here does not mean it is approved or implemented.

## Identified findings

### Instrument selection when creating an asset

**Status: proposal pending decision.**

#### Observed problem

- `CreateAssetForm` asks for `name`, `symbol`, `assetType`, and `currency` as editable inputs.
- `AssetCreateRequestDto` validates presence, length, and enums, but does not verify that name, symbol, type, currency, and market identify a real instrument.
- This permits typos and ambiguous symbols, and users may select an instrument for which market data is unavailable.

#### Proposed direction

Avoid requiring users to manually type an asset's market name and symbol (and, if the catalog supplies reliable data, its type). Users should be able to search by name or symbol, review identified matches, and select the correct instrument.

- The frontend requests matches from a backend/BFF API and shows distinguishable options—such as name, symbol, and exchange/market when available.
- Name and symbol come from the selected result and are linked to a stable identity when the source provides one.
- Derive type when supplied and when mapping to `AssetTypeEnum` is unambiguous. If missing or ambiguous, explicitly decide whether to ask the user or block the selection; do not silently infer it.
- Use the instrument currency when available and supported by Tyche. Do not silently replace it with the portfolio base currency.
- `quantity` and `averagePrice` remain user-entered position data.
- The backend remains authoritative and validates the selection; the browser cannot alter it to claim a different symbol/name.

#### Relevant current state

- The BFF exposes current and historical price reads, but no instrument-search endpoint for the frontend was found.
- Market Data Service's `market_symbols` catalog tracks active symbols based on assets held in portfolios. By itself, it is not a general search catalog and does not necessarily provide name, exchange/market, type, or currency.
- The documented direction is for the browser to enter through the BFF/Portfolio and not expose Market Data Service directly to the frontend. See [Market Price History](../market-data-price-history/market-data-price-history-spike.en.md).

#### Alternatives and trade-offs

1. **Current free-text input:** simple and compatible with manual assets, but allows errors, ambiguous symbols, and assets without market data.
2. **API-backed autocomplete (proposed):** improves identity and guides users, but adds provider integration, latency, coverage, limits, and possible licensing constraints.
3. **Build a complete first-party catalog:** offers more control but requires ingestion and maintenance; its cost is not justified until the need is demonstrated.

#### Open questions

- Which provider/source supports search, which markets it covers, and what licensing terms apply.
- What the canonical identity is: symbol alone or a combination with exchange/market and a stable ID.
- Whether name, type, and currency are supplied reliably and how they map to the Tyche domain.
- How to handle no match, unsupported currencies, private assets, cash, delisted instruments, and manual symbols.
- Whether create should accept a selected instrument ID and which service validates it.
- Whether asset import should reuse the same resolution flow or retain a separate candidate-review workflow.

#### Exit criteria for this finding

- Select a source and confirm coverage, limits, and permitted use.
- Agree on search/selection contracts with unambiguous identity and backend validation.
- Agree on behavior when no match exists or type/currency is missing.
- Verify that name searches distinguish results from different markets.
- Define integration with manual creation and imports without fabricated data or provider credentials in the browser.

### Portfolio and asset valuation metrics

**Status: confirmed finding; semantics and expanded contract pending.**

#### Observed problem

- The current portfolio valuation response includes `baseCurrency` and points with `unrealizedProfitLoss`, `acquisitionCost`, timestamps, price observations, and FX data. It does not return the portfolio's total gross market value.
- `AssetResponse` returns quantity and `averagePrice`, but no recent quote, market value, or per-asset P/L. The latest-quotes endpoint exposes `marketPrice` and `capturedAt`, but that is not an aggregate valuation in the portfolio base currency.
- Therefore, the UI cannot authoritatively display the current total portfolio value or per-asset P/L from `AssetResponse`. Reimplementing sums/conversions in the browser would duplicate rules and could show inconsistent figures when prices/FX are missing or stale.

#### Metrics to consider

- **Total portfolio market value:** current position value in `baseCurrency`, with timestamp/freshness and explicit handling for missing/stale quotes or FX.
- **Portfolio percentage P/L:** the existing valuation spike records a decision to derive `unrealizedProfitLoss / acquisitionCost` in the frontend for each point; when acquisition cost is zero, the percentage is undefined. Before changing this, confirm that decision remains current and whether the same convention applies to the current summary/card figure.
- **Per asset:** observed quote and timestamp, market value, and absolute/percentage unrealized P/L if the UX needs them. Per-asset percentage requires an agreed denominator and zero-cost handling.

#### Proposed direction

Do not assume every metric needs a persisted database column. The Portfolio backend can compose the current response from quantities/positions, MDS quotes, and FX, returning calculated fields with currency and timestamps. Keep the frontend as a consumer/formatter, not a valuation engine. Persistence is justified only if historical snapshots must be retained, not merely to calculate a current response.

Agree whether to extend the existing valuation response or introduce a current portfolio/asset summary contract. The response should make unvalued assets and observation age visible; missing data must not be treated as zero, and stale quotes must not be hidden.

#### Open questions

- What exactly “total value” means: active positions at this instant, and how to handle cash, unpriced assets, closed markets, and old quotes.
- Whether the backend should return aggregate and per-asset metrics in one endpoint or separate them by responsibility/update cadence.
- Which currency and timestamp accompany each value and how the applied FX date is reported.
- Whether to retain the frontend percentage calculation agreed in `portfolio-market-valuation-spike` or include percentage in the response to centralize the rule; define zero-cost behavior.
- Which partial-data policy applies: fail the whole response, return a clearly labelled partial total, or mark value unavailable.

#### Exit criteria for this finding

- Approve value/P&L definitions and denominators (portfolio and asset), including zero and missing-data behavior.
- Agree on a backend contract with decimal amounts, currency, relevant price timestamp, and FX date.
- Verify that the UI distinguishes price/cost, market value/P&L, and fresh/stale/unavailable data without deriving financial figures itself.

### Historical valuation fails when an asset has no initial checkpoint

**Status: reproduced defect; proposal pending implementation.**

#### Observed behavior

- After adding a second asset (for example, `MSFT`) to an existing portfolio, valuation fails with `Market price missing symbol=MSFT useLatestPrice=false useEndCheckpoint=false` when no checkpoint was captured at or before the first point where that asset has a position.
- If the asset is later deleted, `All` still evaluates the historical period when it was held. Soft delete correctly preserves that trace, but does not fix the gap; later checkpoints cannot repair the past point. Therefore the chart may keep failing even after deletion.

#### Primary proposal

Start each asset's historical contribution at its first real checkpoint. Do not value or fabricate points before that observation, do not call the provider for every asset creation, and do not let one asset's missing history fail valuation for the others.

#### Open decisions

- How to aggregate a series when assets first have prices on different dates and how to identify a partial interval/total.
- How to show that an asset has no checkpoint yet and the date from which it contributes.
- Keep missing FX separate; do not address it with fabricated values.
### Trusted-device management: cooldown and possible cross-client inconsistencies

**Status: observed friction; behavior across clients needs investigation.**

#### Observed behavior

- Verification-email sending for an unrecognized device is limited by a **24-hour** cooldown (`AuthLoginHelper.LOGIN_DEVICE_EMAIL_COOLDOWN`).
- The cooldown is stored in Redis under a key associated with `userId`, so the frontend and Postman may share it; a request from one client can prevent the other from sending another email during the cooldown.
- Behavior that appears inconsistent has been observed while testing with the frontend and Postman. It has not yet been confirmed whether this is a bug or the expected effect of a shared cooldown.

#### Impact and open questions

- Users may have no clear way to recover or resend verification when the first email does not arrive or they test from another client.
- Investigate whether cooldown starts on attempt, successful delivery, or provider result, and when it is cleared after errors.
- Reproduce with the same user from frontend and Postman, checking Redis key/TTL, trusted-device state, HTTP responses, and logs; do not expose tokens or sensitive data.
- Decide whether the limit should remain per-user or be separated by environment/client, and what feedback the frontend should show while it is active.

#### Pending UX direction

Show an explicit message that resend is temporarily limited, without implying an email was sent when cooldown prevented it. Do not weaken abuse controls without assessing the security impact.

#### Insufficient information in the trusted-device list

**Status: previously identified UX limitation; confirmed and made more evident by frontend integration.**

The need for better information about trusted devices had already been identified. Integrating the UI with the actual contract made the gap clearer: `TrustedDeviceResponse` exposes only `id`, `createdAt`, `lastUsedAt`, and `expiresAt`; the list provides no device name, browser/platform, location/IP, or indicator identifying the current device. The UI can therefore show only timestamps and an identifier; it must not invent identity or claim to know which device is current.

The per-row delete/revoke action also lacks enough context for users to confidently choose which device to revoke. This is particularly awkward alongside the 24-hour verification cooldown documented above: losing trust in or revoking a device may complicate access, while the screen currently cannot help users distinguish it.

**Pending investigation/design:** determine which safe, stable metadata the backend can provide (for example, a server-derived device label and an explicit current-device signal), what data should be avoided for privacy, and how revocation should be confirmed. Do not expose tokens, sensitive fingerprints, or browser-inferred identity. Also agree on behavior and recovery after revoking the current device.
### Portfolio data export

**Status: future-story idea; scope and contract remain open.**

No export endpoints were found in Portfolio Service/BFF, and no export feature was found in the inspected frontend. This could help users keep a copy of their data or analyze it outside Tyche Wealth.

**Initial direction to evaluate:** export one portfolio as a backend-generated CSV containing portfolio and asset data—for example, name, symbol, type, currency, quantity, and average purchase price. BFF/Portfolio must authorize the download using the session and user ownership; the frontend should not reconstruct financial exports from partial data. If prices or valuations are included, define currency, timestamp, and handling for missing/stale data. CSV output must be protected against formula injection in user-controlled values.

**Open questions:** one portfolio or all; format and fields; whether to include history/valuations; size limits and pagination; filename and MIME type; and privacy controls. CSV is a candidate for an MVP, not an approved decision. Defer all-portfolio exports and additional formats until the need is validated.
### User profile photos

**Status: future-story idea; scope and storage remain open.**

The current frontend uses the first letter of the username as the avatar. No image field was found in the current user contract, and no photo upload/management endpoint was found. Consider allowing each user to add or change a profile photo while retaining the initial as a fallback when no image is available.

First define the backend contract and storage; do not store images as base64 in the profile or trust arbitrary browser-provided URLs without validation. Agree on accepted formats and maximum size, authorization for upload/change/delete, content validation and handling, privacy, delivery/caching, and the UI fallback. This is outside the current export and basic account-management stories.## Adding future findings

Add each topic as an independent subsection under `Identified findings`, stating the observed behavior, evidence/paths, impact, possible direction, status, and open questions. Keep proposals marked as proposals until an explicit decision is made.