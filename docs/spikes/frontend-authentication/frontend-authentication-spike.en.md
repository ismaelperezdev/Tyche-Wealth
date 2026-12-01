# Spike: Frontend Authentication through a Gateway/BFF

Versión en español: [frontend-authentication-spike.es.md](frontend-authentication-spike.es.md).

## Status and scope

The frontend edge direction is agreed: one Gateway/BFF service with a server-side session. Contract and implementation details remain open.

This spike groups the work needed for a secure frontend integration and records two separate future ideas—“remember me” and Google sign-in—without turning them into requirements or approved decisions.

## Objective

Let the browser use a single entry point without exposing access or refresh tokens to frontend JavaScript. `user-service`, `portfolio-service`, and `market-data-service` remain responsible for their authentication, authorization, and domain logic.

## Investigation: current state

- There is no Gateway/BFF in the repository. The local frontend uses Vite on `localhost:3002` and can currently target User Service and Portfolio Service directly. The CORS change for development is not the final contract.
- `user-service` login returns Tyche tokens in the JSON body. Portfolio validates the user JWT and resource ownership; Portfolio→MDS calls use separate service authentication. The browser must not call MDS.
- `GET /auth/verify-registration` and `GET /auth/verify-login-device` consume tokens and change state or create a trusted device; both may return the `trusted_device` cookie. Email-link scanners can open them without an explicit user action.
- `TrustedDeviceManager` persists the token hash in `trusted_devices` and limits each user to 3 trusted devices. Login uses the `trusted_device` cookie to recognize the device; the cookie is `HttpOnly`, `SameSite=Lax`, and has a `maxAge` of `Integer.MAX_VALUE` seconds. User Service logout revokes the associated refresh token and access token(s), but does not delete the trusted-device record or expire that cookie. There is no operation/controller to list or revoke trusted devices.
- `GET /auth/forgot-password` accepts a body containing the email, creates a token, and requests an email. GET-with-body is unreliable with `fetch` and does not accurately represent a side-effecting operation.
- There is no operation that consumes the recovery token and sets a new password. The authenticated password-change endpoint requires the current password and does not provide account recovery.
- `AuthLoginHelper.login` revokes the user’s active refresh tokens before issuing another: a new login invalidates previous renewable sessions.
- Verification and recovery URLs are configured in `user-service`. Registration schedules email delivery after commit; its response does not by itself guarantee delivery by the provider.

Security context findings are recorded in [`docs/cibersecurity-informs/2026-11-23`](../../cibersecurity-informs/2026-11-23/); that report does not replace verification of the deployed environment.

## Agreed decision: one Gateway/BFF

Create one edge service combining Gateway routing and BFF responsibilities. Do not initially deploy a generic Gateway and a separate BFF microservice in series.

- The browser talks only to the edge; internal services are not browser endpoints.
- The BFF obtains Tyche tokens from `user-service` and stores them server-side, associated with an opaque session.
- The browser receives only a random, non-credential-bearing session cookie, configured `HttpOnly`, `Secure`, `SameSite`, and with the smallest appropriate host/path scope.
- The BFF resolves the session, calls existing services with the corresponding bearer, and manages refresh and logout. It does not issue its own tokens or replace each microservice’s authentication/authorization.
- Portfolio retains its technical credential for MDS; the user’s browser session is not reused as a service-to-service identity.
- The edge may provide explicit allowlisted routing, TLS/edge headers, technical limits, timeouts, correlation, and metrics. Domain limits remain in the microservices; their domain rate limiting is not duplicated.

Session storage, TTL, Gateway technology (servlet/MVC or reactive), failure policy, and the precise browser→BFF contract remain to be decided. Traditional Spring Cloud Gateway is reactive, while the existing services use Spring MVC. If Redis is selected for sessions, do not assume the current local Compose configuration—with no authentication configured—is suitable for a shared environment.

## Required contracts and flows

### Browser session

1. Login reaches the BFF, which calls `user-service`, stores the Tyche tokens, and returns only the UI-required non-sensitive profile plus the opaque cookie.
2. Later requests use the cookie. The BFF resolves the session and adds the Tyche bearer when calling Portfolio or protected User Service operations.
3. On refresh, the BFF updates the session safely under concurrent requests.
4. Logout revokes tokens through `user-service`, deletes the session, and expires the cookie.

Cookie-authenticated mutating operations require CSRF protection. If CORS is needed, allow only the frontend origin and explicitly allow credentials; never use a wildcard with cookies. Trust `Forwarded`/`X-Forwarded-*` only when they come from the Gateway.

### Email and device verification

Email links should open frontend pages. Loading a page must not consume the token: the page explains the action and, after explicit confirmation, sends a POST to the BFF, which delegates to User Service. The BFF must preserve the `trusted_device` behavior with correct cookie attributes and domain; it must not blindly forward incompatible backend attributes.

### Password recovery

Recommended contract:

- `POST /auth/forgot-password`: accepts an email, requests the recovery email, and responds without revealing whether the account exists. Keep the existing rate limit.
- `POST /auth/reset-password`: accepts a token and new password; validates purpose/expiration, updates the password, and consumes the token exactly once, including under concurrent requests.

The email links to a frontend page that collects the new password and submits the token on completion. Define how the reset invalidates existing refresh tokens and BFF sessions; do not assume that changing a password automatically revokes every issued access token.

## Future ideas (not selected)

### “Remember me” / persistent session

Not required for the first frontend. The human access token has a default TTL of 900 seconds; the refresh token has a configurable TTL, defaulting to 86400 seconds in `application.properties`. The BFF session has its own TTL. In addition, the current login revokes the user’s active refresh tokens, so multiple devices do not maintain independent renewable sessions.

If product needs it, decide what “remember” means (closing a tab or browser, duration, inactivity), whether sessions are per device, how they are revoked, and what password change/reset does. Do not increase the global TTL as a substitute for a session policy. One possible direction is a per-device BFF session and refresh token with explicit expiration and individual revocation; this is not approved.

### Google sign-in

Not required for the first frontend. Human authentication is custom; the existing Authorization Server covers only OAuth2 Client Credentials for internal services.

If revisited, Google should prove identity through OAuth/OIDC and `user-service` should continue issuing Tyche tokens. Do not send Google tokens to Portfolio/MDS or collect the user’s Google password. Identify the Google link by the provider’s stable `sub`, not email alone.

Open decisions include new-account and username handling, verified-email semantics, linking an existing Tyche account (automatic only under explicit trust conditions or confirmed with the existing password/session), unlinking, deleted accounts, trusted-device behavior, and recovery. Do not silently link on email without agreeing to the risk.

## Edge alternatives considered

- **Separate Gateway and BFF deployments:** separates responsibilities but adds a hop, configuration, and operations; not justified initially.
- **Infrastructure proxy in front of the BFF:** valid if the platform already provides one; does not require another Java Gateway microservice.
- **Frontend calling microservices directly with bearer tokens:** reuses current contracts, but exposes tokens to the browser and keeps direct access/CORS; it does not meet the agreed direction.

## Open questions before implementation

- Login contract and profile fields visible to the browser.
- Cookie name, host/path, absolute expiration, and idle timeout.
- Session store, availability, TTL, atomic refresh, and concurrency handling.
- CSRF approach and final frontend origin configuration.
- Whether the MVP accepts one renewable session per user or requires multiple sessions.
- Policy for direct microservice ports in development versus shared deployments.
- Error/timeout policy; no generic retries for non-idempotent operations.
- Decide the trusted-device management and revocation flow: how to identify/list devices and revoke one to free one of the 3 slots. Revocation invalidates the record/hash in the backend, making any cookie left on a remote device unusable; the response can only expire the current browser’s cookie when applicable. A trusted device is persistent and independent of normal logout; do not assume logout revokes it.

## Derived stories

1. Close the browser→Gateway/BFF contract, cookie, and CSRF design.
2. Build the single edge service with allowlisted routes, TLS, and private service connectivity.
3. Implement server-side sessions, login, refresh, logout, and concurrency handling.
4. Change registration/device verification to explicit POST confirmation and adapt `trusted_device`.
5. Change recovery initiation to POST and implement password-reset completion.
6. Point email URLs to frontend pages and define messages that do not promise confirmed delivery.
7. Configure Vite to use the edge and remove direct browser calls to microservices.
8. Add tests for sessions/cookies, CSRF, refresh/logout, verification, recovery, and route isolation.
9. Implement trusted-device management and revocation to recover slots: revoke the record/token hash in the backend so any cookie remaining on a remote device becomes unusable; use the response to expire only the current browser’s cookie when applicable.

“Remember me” and Google sign-in become stories only when a product decision justifies revisiting them.
