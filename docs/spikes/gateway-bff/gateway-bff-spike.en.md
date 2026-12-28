# Spike: Spring Boot Gateway/BFF for the Frontend

## Investigation

This spike investigates adding one edge service combining BFF responsibilities with an API Gateway that has explicit routes. The agreed direction is a Spring Boot MVC service, a single instance, and in-memory sessions. A VPS, Cloudflare, and production-edge configuration are deferred until the frontend is further along.

The browser will communicate with the BFF and will not receive Tyche access or refresh tokens. The BFF will authenticate the browser session and delegate to the existing services. User Service remains responsible for credential validation and account operations; Portfolio remains responsible for validating Tyche tokens and authorizing access to its resources.

### Current state

The repository has no Gateway/BFF. The root `pom.xml` includes libraries, a client, User Service, Portfolio Service, and Market Data Service. The new service would be added as an independent module, for example `services/gateway-bff`.

The frontend calls User Service directly through `frontend/src/features/auth/api/authApi.ts`, and `frontend/vite.config.ts` proxies directly to services. The login submit handler in `frontend/src/pages/login/LoginPage.tsx` currently simulates an invalid-credentials error; the frontend has no real login API call or Portfolio API calls yet. Portfolio routes included in the BFF should correspond to planned frontend capabilities, not automatically copy its entire API.

### Existing flows to reuse

- `AuthApi` (`services/user-service/src/main/java/com/tychewealth/controller/AuthApi.java`) defines POST operations for registration, login, refresh, logout, registration/device verification, password recovery/reset, and verification resend.
- `UserApi` (`services/user-service/src/main/java/com/tychewealth/controller/UserApi.java`) defines profile retrieval/update, password change, and account deletion.
- `AuthLoginHelper.login()` validates the trusted device, issues tokens, and revokes the user's previously active refresh tokens. Therefore, the current system does not provide independently renewable sessions per device.
- `AuthServiceImpl.refresh()` rotates the refresh token; the BFF must serialize refresh per session so simultaneous requests do not rotate the same token concurrently.
- `AuthServiceImpl.logout()` revokes the persisted refresh token through `AuthRefreshTokenHelper.validateRefreshToken()`. It also revokes the access token from the `Authorization` header when supplied, and the access token linked to the refresh token in Redis when that mapping exists. `TokenStateStore.unlinkRefreshToken()` removes the mapping after commit. The BFF must send both tokens on logout.
- Verification responses return a `trusted_device` cookie through `Set-Cookie`. `TrustedDeviceManager` creates it with `HttpOnly`, `SameSite=Lax`, path `/`, and a long lifetime. The BFF must forward the incoming cookie on login and return the cookie issued by User Service to the browser.
- `PortfolioApi` (`services/portfolio-service/src/main/java/com/tychewealth/controller/PortfolioApi.java`) defines portfolio listing, retrieval, create/update/delete, and valuation operations.
- `AssetApi` (`services/portfolio-service/src/main/java/com/tychewealth/controller/AssetApi.java`) defines asset operations, file import, and import-result retrieval.
- `PortfolioMarketDataApi` (`services/portfolio-service/src/main/java/com/tychewealth/controller/PortfolioMarketDataApi.java`) defines latest and historical price reads.
- User Service and Portfolio use stateless JWT authentication. Portfolio validates the authenticated principal and resource ownership; the BFF does not replace those decisions.

## Problems and Constraints

- The BFF introduces cookie-based browser sessions, unlike the stateless authentication of the microservices. It must validate sessions on protected routes and apply CSRF protection to mutating operations.
- Sessions will be stored in memory. Restarting the BFF will close sessions; this is accepted. The initial deployment is one instance and requires no distributed coordination.
- `AuthLoginHelper.login()` revokes previously active refresh tokens for the user. The BFF cannot offer independently renewable sessions per device without a separate User Service change.
- User Service rate limiting defaults to `HttpServletRequest.getRemoteAddr()`. With the BFF in front, User Service will see the BFF's IP. The resolver trusts the forwarded IP only when the request includes the configured internal BFF secret; otherwise it ignores the forwarded IP and uses `getRemoteAddr()`.
- Do not accept client IP from an arbitrary browser-supplied header. The BFF obtains it from the incoming connection and sets/overwrites an internal header when calling User Service. No frontend changes are needed.
- In local development, the BFF and User Service use a shared internal secret configured outside the source code. IP resolution behind Cloudflare/VPS and the trusted proxy chain will be configured later, for production.
- Portfolio uses the authenticated `userId` for rate limits on protected routes. Forwarded IP is primarily relevant to User Service's IP-based limits.
- `libraries/redis-support` provides `RateLimitStore` and `RedisRateLimitStore`, but not session storage. Redis-backed sessions would require Spring Session Redis or another solution and are a future option, not an MVP requirement.
- Portfolio limits imported files to 3 MiB (`app.asset.import.validation.max-file-size-bytes`). The BFF must preserve that limit and configure operation-appropriate timeouts, especially for imports.
- No global rate limit will be added to the BFF. Existing per-operation limits stay in the services; WAF and a global IP limit will be considered when production infrastructure is prepared.
- Existing logout revokes the refresh token and, in the normal flow, its associated access token. `Authorization` is optional; the BFF will always send both tokens. No additional mandatory logout fix was identified.
- Logout does not revoke or remove the `trusted_device` cookie; it identifies a recognized device and is independent of the authenticated session. The BFF expires only its own session cookie.

## Possible Options

### Option: Combined Spring Boot MVC Gateway/BFF

#### Approach

Create one Spring MVC edge service with allowlisted BFF endpoints, browser sessions, and explicit HTTP clients to User Service and Portfolio.

#### Expected Changes

- Add a service module to the Maven reactor.
- Add BFF endpoints, session management, and CSRF security.
- Add HTTP clients with configurable destinations and timeouts.
- Adapt the frontend and Vite proxy.
- Forward client IP to User Service through a trusted internal header.

#### Advantages

- Matches the Spring MVC model used by existing services.
- Keeps frontend routes explicit and auditable.
- Adds browser sessions without duplicating microservice business logic or authorization.

#### Disadvantages

- Adds a Spring Boot process and explicit session/token lifecycle responsibilities.

### Option: Spring Cloud Gateway with a reactive BFF

#### Approach

Use Spring Cloud Gateway for routing and filters and implement BFF session operations on its reactive stack.

#### Expected Changes

- Gateway dependencies and configuration.
- BFF endpoints and reactive clients.
- Tests and security adapted to the reactive model.

#### Advantages

- Provides generic routing and filters ready for configuration.

#### Disadvantages

- Introduces a reactive model different from the MVC used by existing services.
- There is no current need for dynamic routing to justify the cost, and it does not remove BFF session management.

### Option: Separate generic Gateway and BFF deployments

#### Approach

Deploy a generic Gateway in front of a separate BFF service.

#### Expected Changes

- Two services, routing between them, and an additional network hop per request.

#### Advantages

- Separates generic proxying from frontend-specific logic.

#### Disadvantages

- Adds operational complexity without a currently identified need.

### Option: Redis-backed sessions

#### Approach

Store sessions in Redis to survive restarts and share state across future instances.

#### Expected Changes

- Add Spring Session Redis or another session implementation, with TTL and serialization configuration.

#### Advantages

- Sessions survive restarts and can be shared by future instances.

#### Disadvantages

- Adds configuration and a dependency when users can log in again after a restart. The current `redis-support` library does not implement sessions.

### Option: Global rate limiting in the BFF

#### Approach

Apply a global IP limit in the BFF in addition to the services' existing per-operation limits.

#### Expected Changes

- Additional counters, configuration, and metrics in the BFF.
- Coordination with service-level rate-limit policies.

#### Advantages

- Can reject general traffic before calling downstream services.

#### Disadvantages

- Duplicates existing policies and can affect users sharing an IP. This protection is deferred to a WAF or edge infrastructure in production.

## Chosen Solution

### Decision

Create one **Spring Boot MVC Gateway/BFF**, with one instance and in-memory sessions. It exposes a static allowlist of planned frontend operations; there will be no generic proxy or dynamic routing.

The BFF authenticates browser sessions and keeps Tyche tokens out of JavaScript. User Service continues validating credentials and account operations; Portfolio continues validating identity and resource authorization. The BFF forwards to User Service the client IP obtained from the incoming connection through an internal header set server-side. In local development, User Service trusts it only when the configured internal BFF secret is also present. If the credential is missing or does not match, User Service ignores the forwarded IP and uses `getRemoteAddr()`.

MVC is selected because the current need is a frontend facade with sessions and explicit calls, not dynamic routing. In-memory sessions are selected because restart logout is acceptable and multiple instances are not required. Redis remains an evolution if surviving restarts becomes necessary.

No global rate limiter will be added to the BFF. Per-operation limits remain in the services; global IP protection and Cloudflare/WAF are deferred to production preparation. Before public exposure, ingress/WAF must rate-limit requests to public endpoints that create browser sessions, starting with `GET /api/csrf` and including login when implemented. The origin must not be reachable through a path that bypasses these controls. This reduces session-exhaustion risk but is not a guarantee against distributed denial of service.

### Detailed Design

#### Existing Classes to Modify

**`AuthRateLimitConfig`**
Path: `services/user-service/src/main/java/com/tychewealth/config/AuthRateLimitConfig.java`

It registers the rate-limit interceptor and wires the trusted client-IP resolver as its client-key resolver.

**`TrustedClientIpResolver`**
Path: `services/user-service/src/main/java/com/tychewealth/security/support/TrustedClientIpResolver.java`

It accepts the forwarded client IP only when the request presents the configured shared secret; otherwise it falls back to `getRemoteAddr()`.

**`authApi.ts` and `LoginPage.tsx`**
Paths: `frontend/src/features/auth/api/authApi.ts`, `frontend/src/pages/login/LoginPage.tsx`

Change them to use the BFF. The currently simulated frontend login will call the new BFF endpoint. Tyche tokens will not be returned to the browser.

**`vite.config.ts`**
Path: `frontend/vite.config.ts`

The development proxy will stop pointing directly to User Service and Portfolio and direct requests to the BFF.

The `AuthApi`, `UserApi`, `PortfolioApi`, `AssetApi`, and `PortfolioMarketDataApi` contracts will be reused as downstream APIs; no changes to them are planned solely to add the BFF.

#### New Classes to Create

**BFF controllers by area**
Suggested path: `services/gateway-bff/src/main/java/com/tychewealth/controller/`

Expose only planned frontend routes for authentication, account, and Portfolio. Do not create a catch-all proxy controller.

**BFF session service**
Suggested path: `services/gateway-bff/src/main/java/com/tychewealth/service/`

Coordinate login, session validation, refresh, expiration, and logout. Store the identity and required Tyche tokens in memory. No interchangeable storage layer or distributed coordination is needed for one instance.

**Client IP resolution and forwarding**

The BFF obtains the client IP from the incoming connection and sets or overwrites the internal header when calling User Service. In local development, User Service's rate-limit resolver trusts that header only when the configured internal secret is valid; otherwise it uses `getRemoteAddr()`. The actual external proxy chain will be configured in production.

#### Component Interaction and Flow

1. The frontend calls the BFF; it does not receive Tyche tokens.
2. At login, the BFF calls `AuthApi.login`; User Service validates credentials and device trust.
3. The BFF stores the returned tokens in its in-memory session and returns an opaque session cookie and public user information.
4. Each protected route validates the session. Mutating operations require CSRF protection.
5. The BFF calls User Service or Portfolio with the bearer token. If access-token refresh is needed, it serializes refresh per session and updates the session before releasing concurrent requests.
6. Services continue token validation, and Portfolio retains ownership checks.
7. For IP-limited User Service routes, the BFF sets client IP in an internal header; User Service uses it only when the request presents the valid internal BFF secret.
8. The BFF forwards `trusted_device` during login and returns verification `Set-Cookie` responses to the browser.
9. At logout, the BFF sends both refresh and access tokens, invalidates the local session, and expires only its own session cookie, even if User Service is unavailable. It does not remove or expire `trusted_device`, which identifies a recognized device.

#### Implementation Outline

Open implementation decisions will be resolved in the story listed below, before writing the corresponding code. The spike intentionally does not choose among the marked alternatives in advance.

1. **BFF-01 — BFF bootstrap:** add the Maven module and prepare the Spring Boot MVC service without implementing downstream operations yet.
2. **BFF-02 — HTTP client modules:** create independent modules under `clients/` for User Service and Portfolio and include them in the reactor. Define the required contracts and implement concrete `RestClient` clients for the approved downstream operations, attaching bearer tokens as appropriate and configuring destinations and per-operation timeouts. The BFF will depend on these modules; avoid interfaces with one implementation unless a real structural need appears.
3. **BFF-03 — Client IP and User Service rate limits:** obtain the IP at the BFF and forward it in an internal header; configure the existing resolver and test that browser-supplied headers are not trusted. In local development, identify the BFF with an internal secret configured outside the source code.
4. **BFF-04 — Browser session and security:** implement Spring Security with `HttpSession` and the policies agreed below before login.
5. **BFF-05 — AuthApi:** implement the BFF endpoints corresponding to `AuthApi`: login, per-session serialized refresh, logout, registration, verification, verification resend, and password recovery/reset. Propagate `trusted_device`, translate User Service errors while preserving their structured contract when safe, and return generic BFF errors for upstream failures as agreed below. Apply the best-effort revocation policy as well.
6. **BFF-06 — Cross-service safe integration:** apply the common failure/timeout policy outside `AuthApi` without exposing internal details. Maintain safe logging that excludes credentials, tokens, and downstream bodies. Cross-service correlation is a future improvement outside the MVP.
7. **BFF-07 — UserApi:** expose the agreed allowlist: retrieve/update the current profile, change password, delete the account, list trusted devices, and revoke a trusted device.
8. **BFF-08 — PortfolioApi:** expose all `PortfolioApi` endpoints: list, retrieve, value, create, update, and delete portfolios.
9. **BFF-09 — AssetApi and PortfolioMarketDataApi:** expose all asset management/import and market-price query endpoints, preserving payload limits and appropriate timeouts.
10. **BFF-10 — Frontend integration by flow:** switch each flow to the BFF and test it end to end; never return Tyche tokens to JavaScript.
11. **Production, outside MVP:** configure the VPS, Cloudflare/WAF, TLS, origin firewall, and actual proxy chain when preparing deployment.

## Open Questions

The following questions are intentionally left open for resolution in the indicated stories:

- **BFF-02 — Initial downstream operations:** which User Service and Portfolio operations the initial frontend flows need, so client contracts stay limited to what is required.
- **BFF-08 / BFF-09 — Allowlist:** scope agreed: all of `PortfolioApi` in BFF-08 and all of `AssetApi` together with `PortfolioMarketDataApi` in BFF-09, since the frontend uses all their endpoints. The BFF-07 User allowlist is also implemented.
- **BFF-06 — Correlation:** whether and how to add cross-service correlation remains a future improvement. The current implementation deliberately does not propagate correlation IDs; safe failure handling is covered by the shared handler and a User route integration test.

VPS, Cloudflare/WAF, and trust in external proxies are explicitly deferred until production and do not block local BFF development.

As a future improvement outside BFF-03, consider a more permissive fallback rate-limit quota for requests that include forwarded-IP metadata without a valid BFF credential. The forwarded IP would still be ignored, and the current `getRemoteAddr()` fallback could group all requests arriving through the BFF. The quota and its scope should be decided using traffic data; this is not part of the current implementation and does not change existing quotas.

### Session inactivity and polling

The initial version will use native `HttpSession` idle expiration, accepting that polling requests associated with the session also count as activity. Human-activity detection and renewal based on frontend activity signals will not be implemented. The agreed expiration values are recorded below.

As a future improvement, consider excluding polling operations from idle-deadline renewal. Merely skipping them in an interceptor is not enough: the container still updates `HttpSession` activity. This would require recording the last relevant activity in the BFF and checking expiration on every protected route, including polling, while retaining container expiration for cleanup. This is outside the current BFF-04 scope and must be specified using the actual endpoints.

## Agreed BFF-04 and BFF-05 decisions

These decisions define behavior to implement, not functionality already available.

### Browser session and security

- Use Spring Security with `HttpSession`, in-memory sessions, and one instance. Frontend and BFF share the same origin; use the Vite proxy in development.
- Cookie `TYCHE_SESSION`: `HttpOnly=true`, `SameSite=Lax`, no `Domain`, `Path=/`, and no `Max-Age`. Use `Secure=true` in production, disabled only for local HTTP development. Rotate the identifier after successful authentication to prevent session fixation.
- Native idle expiration of 30 minutes and an absolute lifetime of 8 hours from successful authentication, checked on every protected request. Both configurable. Refreshing tokens does not reset the absolute lifetime. Polling counts as activity for now.
- Missing or expired session: 401 JSON on protected routes without redirects. CSRF protection may first reject a mutating request without a valid token with 403.
- Store the CSRF token in the session. Return token and header name through public `GET /api/csrf` with `Cache-Control: no-store`. Keep it only in frontend memory and send it in `X-CSRF-TOKEN` for POST, PUT, PATCH, and DELETE. Protect login and logout too; obtain a new token after both. Missing or invalid CSRF: 403 JSON without redirects. CSRF does not protect against XSS; Tyche access and refresh tokens remain exclusively in the BFF.
- Count anonymous sessions (including CSRF sessions) and authenticated sessions against Tomcat's per-instance `ManagerBase.maxActiveSessions`, configured by `app.session.max-sessions=${BFF_SESSION_MAX_SESSIONS:1000}`. At capacity, reject new sessions with 503 JSON without evicting or blocking existing ones. Tomcat checks the active count before inserting a new session without synchronizing the whole operation, so simultaneous creation can temporarily exceed the configured limit; this small race is accepted. Do not introduce a per-user cap yet. Runtime configuration belongs in properties and environment variables, not the POM; Kubernetes can supply environment-specific values.

### AuthApi errors

- Preserve User Service's status and structured body for valid 4xx responses, including its public codes and descriptions. Do not replace functional microservice errors with BFF codes.
- Hide upstream 5xx bodies and return a generic BFF error. Map connection failures to 503 and timeouts to 504; use 502 for other unclassified integration failures.
- If refresh no longer finds BFF authentication (for example, after a concurrent logout), return 401 with the `BFF-001` JSON contract and `Cache-Control: no-store`; do not call User Service without a refresh token.

### Best-effort revocation and accepted risks

- On logout and expiration, attempt revocation in User Service, sending refresh and access tokens according to the existing contract. Always close the local session even if revocation fails. On explicit logout, also expire the BFF's own cookie; do not remove `trusted_device`.
- Expiration revocation uses asynchronous execution with bounded capacity and timeout, without blocking HTTP calls in the destruction listener. Avoid duplicate revocations across paths and refine coordination with concurrent refresh in BFF-05. Durable delivery and persistent retries are not guaranteed.
- **Accepted residual risk:** an abrupt BFF process crash or revocation failure can leave the refresh token valid in User Service until its TTL or later revocation. Losing the local session does NOT revoke the remote token. If that token had been stolen, it could still be used during this window. This is a limitation of in-memory sessions, not a remote-logout guarantee.
- Closing the page or browser or losing connectivity is not logout and does not guarantee notification to the BFF. Browsers may restore session cookies. The frontend is not responsible for guaranteeing revocation when the page closes.
- Before production, review the actual refresh TTL and risk acceptance. Guaranteed revocation after a crash requires another mechanism, such as persistent tracking and reconciliation; it is outside the current scope.

### Pending details and future improvements

- Before public deployment: configure and verify the ingress/WAF rate limit for public session-creating endpoints and ensure there is no direct route to the BFF that bypasses it.
- BFF-04: the CSRF route is `/api/csrf`; the native Tomcat session cap and its accepted transient concurrency race are implemented.
- BFF-05 (`AuthApi`): endpoints and downstream auth-error translation are implemented. Asynchronous expiration revocation remains: retain required tokens before discarding them and specify capacity, timeout, and executor-rejection handling.
- BFF-06: the common `ErrorHandler` maps downstream failures and logs only safe metadata. A User route integration test verifies downstream error translation outside `AuthApi`, including timeout, availability, and generic failures. Correlation-ID implementation and propagation are not included.
- Future, outside the MVP: evaluate request correlation across the BFF, User Service, and Portfolio when diagnostic needs justify it. Deferred to avoid cross-service complexity without sufficient current need. No header, format, or propagation mechanism is selected yet; consider a correlation ID or distributed tracing when addressing this improvement.
- BFF-07 (`UserApi`): implemented allowlist: `GET /api/user/me`, `PATCH /api/user/me`, `PATCH /api/user/me/password`, `DELETE /api/user/me`, `GET /api/user/me/trusted-devices`, and `DELETE /api/user/me/trusted-devices/{deviceId}`. Controller unit/integration tests cover response contracts, security, cookies, and downstream errors. User Service remains responsible for account business validation.
- Future: evaluate excluding polling from idle renewal using actual endpoints, without frontend human-activity detection. Revisit storage and coordination before introducing replicas: a per-instance cap is not a Kubernetes-wide cap.

### Discovered defect — request identity and authentication replacement (open)

- **Severity: high.** A User request admitted for account A can overlap a successful login as B on the same `HttpSession`. `login()` rotates the ID and replaces authentication; `BffUserService` can subsequently read B's bearer token and execute the operation against that account. For `DELETE /api/user/me`, this can delete account B; the other allowlisted User operations are affected as well.
- `synchronized (session)` serializes services but does not bind the filters' earlier authorization decision to the credentials selected under the lock. Clearing the CSRF token does not withdraw a request that already passed validation. This is distinct from the transient session-capacity race accepted in BFF-04.
- **Required before merge:** preserve the admitted request identity and authentication generation and, under the lock, reject the request before calling User Service if they no longer match current authentication. The proposal is to change the generation on every successful login (including the same account) and retain it during a normal refresh; the concrete mechanism still requires design and implementation.
- Add deterministic overlap tests: a request admitted before replacement must not use the successor bearer or affect its account; also cover a new login to the same account and refresh without a generation change.
- A correlation ID only helps diagnosis; it neither binds the request to its identity nor fixes the race. Cross-service correlation remains outside the scope of this correction.
- **Status:** defect confirmed by code inspection; correction and regression tests remain pending. BFF-07 routes are implemented, but the change must not be considered merge-ready while this defect remains.

### Discovered defect — logout blocked by Portfolio I/O (open)

- **Severity: high.** `BffPortfolioService` and `BffAssetServiceImpl` hold `synchronized (session)` during HTTP calls to Portfolio Service. `logout()` and `refresh()` need the same lock, so a slow response delays session controls even when User Service is available. In addition to Portfolio operations, `importAssets` holds the lock during Portfolio's synchronous call, which waits for extraction and AI processing; this variant expands the work that can block session closure relative to the merge base.
- PortfolioClient configures a 100-second read timeout by default, which also applies to the synchronous import response. Waiting for the lock has no separate timeout, and the read timeout is not a global logout deadline, especially when other requests compete for the same session. The browser receives the expired session cookie only when logout responds.
- The impact is a same-session delay, not evidence that revocation fails after logout completes. Closing the session or restarting the BFF does not undo a committed write or disclosure; neither guarantees cancellation of an operation already received by the downstream service.
- **Required before merge:** isolate session closure from Portfolio I/O without holding this lock during the remote call, while preserving authorization rules for in-flight requests. Coordinate the design with the pending identity/generation check for User and Portfolio; simply moving the call outside the synchronized block without defining its interaction with login, refresh, and logout is insufficient. The concrete mechanism still requires design and implementation.
- Add deterministic concurrency tests with a held Portfolio call: verify that logout can invalidate the session locally and begin revocation without waiting for that call to be released; also verify that overlapping requests never use successor credentials and define/test behavior for operations already forwarded downstream.
- **Status:** confirmed by source inspection; correction and regression tests remain pending. This is separate from authentication replacement, although both require coordinated session lifecycle handling.

### Discovered defect — import preview deleted before batch commit (open)

- **Severity: medium.** For `CREATE` with an `importId`, `AssetServiceImpl.createBatchFromImportedAssets()` calls `AssetCreateHelper.createBatch()`, which runs `saveAllAndFlush()`, and then deletes the import result from Redis before the transaction completes and commits. A flush does not commit the transaction.
- If the commit fails, the assets roll back in the database, but the preview has already been deleted from Redis. `retrieveImportedAssets()` cannot recover it even after both stores are available again.
- A caller that retained the selected payload can resubmit it. Otherwise, the caller must upload the file again; AI processing is not guaranteed to reproduce the same preview. This ordering predates the direct Portfolio API change; the new BFF workflow exposes it to the browser but does not introduce it.
- **Portfolio-owned correction:** preserve preview recovery until the batch commit succeeds. Add a deterministic regression test that forces commit failure after flush and verifies that lookup returns the original preview.
- **Status:** confirmed by inspection of transaction ordering; correction and regression test remain pending.

### Discovered defect — import handle shared by accepted previews (open)

- **Severity: medium.** `importId` is derived from the file name and contents, and the accepted result is stored in Redis under a key formed from `userId` and `importId`. A repeat upload of the same file by the same user can overwrite the earlier preview at that key.
- A delayed `DISCARD` or successful `CREATE` from an earlier tab deletes the current key by `userId` and `importId`, without identifying which preview instance the action targeted. For `CREATE`, the submitted assets can come from the earlier preview while cleanup deletes the newer one. The latest preview lookup can be lost without any commit failure.
- The `userId` scope prevents cross-account deletion but does not distinguish concurrent attempts within one account. This behavior exists on Portfolio's direct API; the new BFF workflow exposes it to the browser but does not introduce it.
- **Portfolio-owned correction:** give each import attempt/accepted preview its own handle and make lookup and cleanup target that instance. Content-addressed extraction caching can remain separate. Add deterministic concurrency tests for a repeated upload followed by a delayed `DISCARD`/`CREATE`.
- **Status:** confirmed by inspection of key identity and lifecycle; correction and tests remain pending.

### Discovered defect — writes from forms belonging to a previous session (open)

- **Severity: medium.** A tab can retain an open form after another account signs in in the same browser. Cookies are shared across tabs; submitting `PATCH /api/user/me` to change the username or `POST /api/portfolio/me` to create a portfolio then uses the current session, not the identity under which the form was opened. Creation has no pre-existing `portfolioId` whose ownership check could detect the account change.
- This can also happen when a request receives 401 and `apiFetch` refreshes and replays it after the browser session has changed. Authorization for the current principal may be valid while still differing from the stale tab's intended account. Username availability, quota, and name checks would run against the current account.
- This differs from the already documented race for a request admitted before authentication replacement: here the request can start after the new login, so an authentication-generation check alone does not establish which account the form intended.
- **Future design direction:** add an expected-identity precondition to affected writes and validate it in the BFF against the identity of the session authorizing that request; reject a mismatch before calling User Service or Portfolio Service. The browser-provided value is only a precondition, never a credential or authorization source. The frontend may also notify other tabs and close stale forms as a UX improvement, but that does not replace the server check.
- Add integration tests that keep a form from account A open, switch the session to B, and verify username update and portfolio creation are rejected; also cover 401/refresh replay after an identity change.
- **Status:** risk confirmed by inspecting the current cookie, login, `apiFetch`, and endpoint flows; fix and tests remain pending. No expected-identity precondition was found in these contracts.
