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

No global rate limiter will be added to the BFF. Per-operation limits remain in the services; global IP protection and Cloudflare/WAF are deferred to production preparation.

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
4. **BFF-04 — Browser session and security:** choose Spring Security with `HttpSession` or a concrete alternative; define the session cookie, session-fixation protection, CSRF strategy, absolute/idle expiration, and in-memory session limits. Resolve these before implementing login.
5. **BFF-05 — Authentication lifecycle:** implement login, per-session serialized refresh, logout, and `trusted_device` propagation. Confirm what happens to a backend refresh token when an in-memory session expires or is lost.
6. **BFF-06 — Safe service integration:** define downstream error translation and timeout/failure behavior without exposing internal details; add a correlation ID and propagate it to User Service and Portfolio without logging credentials or tokens.
7. **BFF-07 — User Service account flows:** implement registration, verification, verification resend, password recovery/reset, and the planned profile/account operations.
8. **BFF-08 — Portfolio reads:** refine and expose the planned reads, such as portfolios, valuation, and market data; define the allowlist for these routes and the downstream operations they require.
9. **BFF-09 — Portfolio writes and imports:** refine and expose portfolio/asset creation and updates, file import, and import-result retrieval, preserving payload limits and appropriate timeouts; define the allowlist for these routes.
10. **BFF-10 — Frontend integration by flow:** switch each flow to the BFF and test it end to end; never return Tyche tokens to JavaScript.
11. **Production, outside MVP:** configure the VPS, Cloudflare/WAF, TLS, origin firewall, and actual proxy chain when preparing deployment.

## Open Questions

The following questions are intentionally left open for resolution in the indicated stories:

- **BFF-02 — Initial downstream operations:** which User Service and Portfolio operations the initial frontend flows need, so client contracts stay limited to what is required.
- **BFF-06 / BFF-07 / BFF-08 / BFF-09 — Allowlist:** which exact routes and operations each frontend flow/screen needs. Refine this per story rather than copying APIs the UI will not use.
- **BFF-04 — Session technology:** whether to use Spring Security with `HttpSession` or an alternative. In-memory storage and one instance are decided; the concrete session mechanism is not.
- **BFF-04 — Cookie and session fixation:** exact session-cookie attributes and session-ID rotation behavior at login.
- **BFF-04 — CSRF:** mechanism and frontend-to-BFF contract for sending the CSRF token.
- **BFF-04 — Lifetime and memory:** absolute/idle TTL and whether a per-user session limit is sufficient or an explicit global cap is needed.
- **BFF-05 — Session end and backend refresh token:** what to do with a refresh token that remains active after the BFF session expires or is lost during restart. It may remain active until its TTL (24 hours by default) or a subsequent login.
- **BFF-06 — Error contract and correlation:** public status/body for downstream failures and correlation-ID format. Internal bodies and stack traces must not be exposed.

VPS, Cloudflare/WAF, and trust in external proxies are explicitly deferred until production and do not block local BFF development.

As a future improvement outside BFF-03, consider a more permissive fallback rate-limit quota for requests that include forwarded-IP metadata without a valid BFF credential. The forwarded IP would still be ignored, and the current `getRemoteAddr()` fallback could group all requests arriving through the BFF. The quota and its scope should be decided using traffic data; this is not part of the current implementation and does not change existing quotas.
