# Policy Pulse application security

The four independently built Java services authenticate HTTP requests as OAuth2 Resource Servers. React signs users in through Keycloak using Authorization Code with S256 PKCE. Business authorization is enforced in each owning backend, including individual Customer GraphQL operations and sensitive fields.

This document describes the implemented policy and setup. The [verification report](SECURITY-VERIFICATION-2026-10-29.md) records which builds, tests, and running-system checks passed and what remains unverified. A source implementation or successful compilation alone is not runtime verification.

## Versions and identity configuration

Policy API remains on Spring Boot 3.5.16 and its managed Spring Security 6 line. Billing, Customer, and Notification remain on Spring Boot 4.1.1 and its managed Spring Security 7 line. Resource Server, OAuth2 Client, and test dependencies use their respective Boot dependency management. Forcing Security 6 into Boot 4 would cross the existing framework compatibility boundary; no unrelated framework downgrade was made.

Local Compose runs Keycloak 26.8.1 with its own PostgreSQL database. Realm configuration is in `deploy/local/keycloak/policy-pulse-realm.json`. The browser client is public `policy-pulse-ui`: standard code flow, required S256 PKCE, no implicit flow, no password grant, and no client secret. Its `basic` scope supplies the required JWT subject claim. Redirects and browser origins are explicitly registered for `http://localhost:5173`.

Each backend uses Nimbus through Spring Security to verify RS256 signatures against JWKS, the exact issuer, timestamps, a nonempty subject, and its own audience:

| Backend | Required audience |
| --- | --- |
| Policy API | `policy-api` |
| Billing | `billing-service` |
| Customer | `customer-service` |
| Notification | `notification-service` |

`OIDC_ISSUER` is the canonical browser-visible realm URL. In local Docker it is `http://localhost:8180/realms/policy-pulse`, while `OIDC_JWK_SET_URI` and `OIDC_TOKEN_URI` use Docker DNS `http://keycloak:8080/...`. Validation never substitutes the internal JWKS hostname for the issuer claim. Host-run services use the localhost identity endpoints instead.

## Staff roles and business authorization

Realm roles are mapped to Spring `ROLE_...` authorities only for the expected client. Staff roles are accepted only when `azp=policy-pulse-ui`; a different client's `ADMIN` claim does not grant staff access. Machine clients receive only their explicitly mapped service role. Unknown roles are ignored.

The five staff roles are `ADMIN`, `POLICY_MANAGER`, `BILLING_MANAGER`, `SUPPORT`, and `READ_ONLY`. In the table, **staff** means any of those five roles.

| Service and operation | Authorized staff |
| --- | --- |
| Policy `GET /api/policies`, `/search`, `/{id}` | Staff |
| Policy `POST /api/policies`, `PUT /api/policies/{id}` | ADMIN, POLICY_MANAGER |
| Policy `DELETE /api/policies/{id}` | ADMIN |
| Policy `POST /api/policies/{id}/document` | ADMIN, POLICY_MANAGER |
| Policy `GET /api/policies/{id}/document` | ADMIN, POLICY_MANAGER, SUPPORT |
| Billing `GET /api/payments?policyId=...`, `/{id}` | Staff |
| Billing payment creation, `/{id}/process`, `/{id}/retry` | ADMIN, BILLING_MANAGER |
| Billing `PATCH /api/payments/{id}/status` | ADMIN |
| Customer GraphQL `customer`, `customers`, `customersByPolicyId`, related policies/preferences | Staff |
| Customer GraphQL `createCustomer`, `updateCustomer`, `linkPolicyToCustomer` | ADMIN, POLICY_MANAGER |
| Customer GraphQL `deleteCustomer` | ADMIN |
| Customer GraphQL `setCustomerPreferences` | ADMIN, POLICY_MANAGER, SUPPORT |
| Notification history and `GET /api/notifications/{id}` | Staff |
| Notification `POST /api/notifications/{id}/retry` | ADMIN, SUPPORT |

`SecurityFilterChain` / `SecurityWebFilterChain` require JWT authentication for business routes, and `@PreAuthorize` checks the operation. Business controllers default to `denyAll()` and grant each existing method explicitly. Customer GraphQL uses `POST /graphql`; aliases do not bypass operation authorization. Unauthenticated or invalid-token HTTP requests return 401. A valid token lacking permission gets REST 403 or a GraphQL `errors` entry with `extensions.code=FORBIDDEN` (normally HTTP 200).

**Ownership boundary:** the current domain has customer-policy relationships, but no trusted mapping from an OIDC subject to a customer or tenant. This is a staff application: assigned staff roles intentionally operate across the portfolio. A signed-in user with no staff role cannot obtain customer data by supplying an ID or an untrusted `customer_id` claim. Customer self-service and tenant isolation are not implemented; adding them requires an explicit subject/customer or tenant relationship and repository-level restrictions. Authentication and guessed identifiers do not establish ownership.

## Service-to-service authentication

Existing synchronous HTTP integrations use Spring's OAuth2 Client Credentials support. Each service owns its own confidential client secret; callers obtain, cache, and renew access tokens through Spring's authorized-client manager. Browser tokens are not forwarded between services.

| Caller client | Authority | Permitted integration |
| --- | --- | --- |
| `policy-pulse-customer` | SERVICE_POLICY_READ | Policy `GET /api/policies/{id}` for policy-link validation |
| `policy-pulse-notification` | SERVICE_CUSTOMER_READ | Customer `customersByPolicyId`, contacts and preferences required for recipient resolution |
| `policy-pulse-intelligence` | SERVICE_AI_READ | Specific policy/payment/notification ID reads and a redacted Customer summary query |
| `policy-pulse-monitoring` | SERVICE_METRICS_READ | `GET /actuator/prometheus` on each backend |

Machine roles do not grant business writes or list enumeration. Notification cannot use its recipient lookup token for arbitrary `customer(id)` access. AI cannot resolve Customer names, customer numbers, email, phone, or policy collections. Existing AI tools further redact the owning API responses before returning facts.

Configure `CUSTOMER_CLIENT_SECRET` only in Customer, `NOTIFICATION_CLIENT_SECRET` only in Notification, and `INTELLIGENCE_CLIENT_SECRET` in Policy API when enabling AI/MCP calls. The monitoring platform owns `MONITORING_CLIENT_SECRET`; it does not belong in the UI or ordinary backend pods. Service credentials are supplied by the operator/secret store, never committed. Missing credentials fail when an authenticated outgoing call is required. Customer policy-link validation maps token-acquisition, HTTP, and timeout failures to its upstream-unavailable error without saving the link.

Kafka producers/consumers, database outboxes, Redis locks, and LocalStack S3 retain their existing communication mechanisms. Kafka SASL/TLS configuration remains independent of HTTP JWT authentication.

## Preserved credential boundaries

| Surface | Authentication and authorization |
| --- | --- |
| Policy `/internal/**` AI/MCP | Existing `IntelligenceAccessFilter` with a separate random shared bearer token; disabled routes return 404, browser Origin headers are rejected, and the UI proxy excludes these paths |
| Billing `POST /api/webhooks/stripe` | Stripe signature verification without an ordinary user JWT; absent webhook configuration fails closed |
| Notification gRPC | Existing dedicated token/deadline interceptor; loopback binding remains supported, non-loopback binding requires both TLS and a token |
| `/actuator/health/**`, Policy `/api/health` | Public health probes |
| `/actuator/prometheus` | ADMIN or the monitoring machine authority |
| Other exposed Actuator endpoints | ADMIN |

The AI/MCP shared token authenticates a trusted internal operator with portfolio-wide read access. OAuth client credentials authenticate the subsequent calls from Policy API to business services. Both credentials are required when AI/MCP is enabled. See the Policy repository's `docs/AI-MCP.md` and Notification's [gRPC guide](grpc.md).

## React flow and request handling

The official `keycloak-js` adapter performs code/PKCE login, SSO discovery, token refresh and logout. Authenticated routing blocks protected pages until initialization succeeds and a staff role is present. Role checks hide or disable write controls to explain permissions; backend checks remain authoritative.

Access and refresh tokens remain in adapter memory. No password, client secret, or access/refresh token is stored in React local storage or session storage. The adapter manages temporary login state/PKCE correlation data. Every REST, GraphQL, multipart upload and document-download request obtains a valid bearer token first, and the request helper sends it only to configured service origins/paths. API requests omit cookies and reject redirects. A backend 401 or refresh failure clears the session and prompts sign-in; 403 produces a permission message. Logout also clears the pending-payment draft.

JWT access tokens have a five-minute local lifetime. Logout ends the identity session and refresh capability; an already issued, copied access token may remain valid until expiry because resource servers validate JWTs locally. Immediate per-token revocation is not implemented.

Backend APIs disable session, form and HTTP Basic authentication. CSRF is disabled for these explicit bearer-header APIs, which do not authenticate using browser cookies. CORS permits only configured exact browser origins and required methods/headers, without credentialed cookies. Keycloak's own login/session protections remain managed by Keycloak. Nginx supplies content-security and response headers and excludes internal/management routes from browser proxying.

## Reproducible local startup

Use the existing sibling repository layout under `D:\ReactApps`, Docker Desktop/Compose v2, and Node 22.14+ for migration and browser tests. From Notification's `deploy/local` directory:

```powershell
.\init-env.ps1
docker compose -f compose.yml config --quiet
docker compose -f compose.yml up -d --wait keycloak
node .\upgrade-local-security.mjs
docker compose --parallel 1 -f compose.yml build policy-api billing-service customer-service notification-service ui
docker compose -f compose.yml up -d
docker compose -f compose.yml ps
```

`init-env.ps1` appends only missing random secrets to ignored `.env` and restricts Windows file access. Existing passwords, databases and volumes are preserved. Sequential builds reduce concurrent JVM memory use. A source change requires rebuilding the affected image; an ordinary later restart can use `docker compose -f compose.yml start` without rebuilding.

Keycloak imports the realm only when it does not already exist. `upgrade-local-security.mjs` updates required local scope/monitoring configuration for an existing realm without resetting users or business data. Keep `.env` with the retained database volumes: replacing that file does not rotate passwords already stored in PostgreSQL or Keycloak. Use the identity administration interface for deliberate credential rotation.

Open **http://localhost:5173**, select Sign in, and use a local account. Keycloak runs at **http://localhost:8180**. Read the corresponding generated value privately from ignored `.env`; there are no checked-in default passwords.

| Local account | Realm role | Password entry in `.env` |
| --- | --- | --- |
| `admin` | ADMIN | LOCAL_ADMIN_PASSWORD |
| `policy-manager` | POLICY_MANAGER | LOCAL_POLICY_MANAGER_PASSWORD |
| `billing-manager` | BILLING_MANAGER | LOCAL_BILLING_MANAGER_PASSWORD |
| `support` | SUPPORT | LOCAL_SUPPORT_PASSWORD |
| `reader` | READ_ONLY | LOCAL_READER_PASSWORD |
| `unassigned` | None; protected application access denied | LOCAL_UNASSIGNED_PASSWORD |
| `bootstrap-admin` (master realm administration) | Keycloak administration | KEYCLOAK_ADMIN_PASSWORD |

Generated infrastructure/machine entries also include the four service database passwords, LocalStack access keys, `KEYCLOAK_DB_PASSWORD`, the three business client secrets, `MONITORING_CLIENT_SECRET`, `POLICY_PULSE_INTELLIGENCE_TOKEN`, and `NOTIFICATION_GRPC_AUTH_TOKEN`. React receives only public identity settings.

From the UI repository:

```powershell
npm ci
npm run test:gateway
npm run test:stack -- --security-only
```

The security-only test uses real Keycloak login/logout and API authorization without creating business records. The full `npm run test:stack` also creates uniquely named business records, exercises documents/payments/notifications, and retains its artifacts. To include existing authenticated HTTP smoke, Notification outage recovery and MCP checks after browser cleanup:

```powershell
$env:POLICY_PULSE_FULL_SMOKE = '1'
try { npm run test:stack } finally { Remove-Item Env:POLICY_PULSE_FULL_SMOKE }
```

The wrapper obtains its temporary ADMIN token through browser PKCE and supplies it privately to child smoke processes. Direct `smoke.py` / recovery commands require a separately supplied `POLICY_PULSE_ACCESS_TOKEN`; anonymous business requests now correctly fail. If a slow run exhausts the token lifetime, obtain a fresh session rather than disabling validation. [Local README](../deploy/local/README.md) covers ports and retained workflow/recovery tools.

## Deployment boundary and verification

Local Keycloak uses its development HTTP mode on loopback. Deployment requires an operated identity provider with HTTPS, persistent database, managed credentials, backups, registered HTTPS UI redirects/origins, and appropriate identity administration policies. Configure the canonical issuer consistently in Keycloak and every backend; supply HTTPS JWKS/token endpoints, the UI `KEYCLOAK_URL`, and exact `CORS_ALLOWED_ORIGINS`. The Kubernetes release renderer rejects non-HTTPS identity URLs and wildcard/path-containing browser origins. The local realm's localhost client URLs must be adapted for the deployed UI.

Kubernetes continues to use per-service Secrets and private service/management ports. Configure the Prometheus OAuth2 client with `policy-pulse-monitoring`, its secret, the identity token endpoint and the monitoring client role/audiences; NetworkPolicy alone does not authenticate metric requests. TLS/SASL for Kafka, Redis TLS/ACLs, database TLS and gRPC transport security remain separate deployment responsibilities. See [deployment instructions](../deploy/README.md).

The [verification report](SECURITY-VERIFICATION-2026-10-29.md) distinguishes saved automated results, actual local runtime checks, historical failures, and outstanding external integrations. Local simulated delivery does not verify real SMTP/SMS or Stripe charges, and local rendering/validation does not verify a cloud rollout.
