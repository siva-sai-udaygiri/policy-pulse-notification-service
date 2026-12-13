# Security change inventory

Files created or modified during the Spring Security implementation and its verification continuation. Existing unrelated working-tree edits remain. Created/modified status is relative to the task backup, not Git commit status. Each relative path resolves beneath the exact repository root stated below.

## api

Root: `D:\ReactApps\policy-pulse-api`. Files: 20.

| Status | Relevant file path |
| --- | --- |
| Modified | [Dockerfile](../../policy-pulse-api/Dockerfile) |
| Modified | [docs/AI-MCP.md](../../policy-pulse-api/docs/AI-MCP.md) |
| Modified | [pom.xml](../../policy-pulse-api/pom.xml) |
| Modified | [README.md](../../policy-pulse-api/README.md) |
| Modified | [src/main/java/com/policypulse/api/intelligence/IntelligenceConfiguration.java](../../policy-pulse-api/src/main/java/com/policypulse/api/intelligence/IntelligenceConfiguration.java) |
| Modified | [src/main/java/com/policypulse/api/intelligence/ReadOnlyServiceTools.java](../../policy-pulse-api/src/main/java/com/policypulse/api/intelligence/ReadOnlyServiceTools.java) |
| Modified | [src/main/java/com/policypulse/api/PolicyController.java](../../policy-pulse-api/src/main/java/com/policypulse/api/PolicyController.java) |
| Created | [src/main/java/com/policypulse/api/security/JwtPolicy.java](../../policy-pulse-api/src/main/java/com/policypulse/api/security/JwtPolicy.java) |
| Created | [src/main/java/com/policypulse/api/security/MethodSecurityConfiguration.java](../../policy-pulse-api/src/main/java/com/policypulse/api/security/MethodSecurityConfiguration.java) |
| Created | [src/main/java/com/policypulse/api/security/SecurityConfiguration.java](../../policy-pulse-api/src/main/java/com/policypulse/api/security/SecurityConfiguration.java) |
| Created | [src/main/java/com/policypulse/api/security/ServiceTokenProvider.java](../../policy-pulse-api/src/main/java/com/policypulse/api/security/ServiceTokenProvider.java) |
| Modified | [src/main/resources/application.yml](../../policy-pulse-api/src/main/resources/application.yml) |
| Modified | [src/test/java/com/policypulse/api/intelligence/AssistantHttpIntegrationTest.java](../../policy-pulse-api/src/test/java/com/policypulse/api/intelligence/AssistantHttpIntegrationTest.java) |
| Modified | [src/test/java/com/policypulse/api/intelligence/McpProtocolIntegrationTest.java](../../policy-pulse-api/src/test/java/com/policypulse/api/intelligence/McpProtocolIntegrationTest.java) |
| Modified | [src/test/java/com/policypulse/api/intelligence/ReadOnlyServiceToolsTest.java](../../policy-pulse-api/src/test/java/com/policypulse/api/intelligence/ReadOnlyServiceToolsTest.java) |
| Modified | [src/test/java/com/policypulse/api/PolicyControllerTest.java](../../policy-pulse-api/src/test/java/com/policypulse/api/PolicyControllerTest.java) |
| Created | [src/test/java/com/policypulse/api/security/JwtPolicyTest.java](../../policy-pulse-api/src/test/java/com/policypulse/api/security/JwtPolicyTest.java) |
| Created | [src/test/java/com/policypulse/api/security/SecurityHttpTest.java](../../policy-pulse-api/src/test/java/com/policypulse/api/security/SecurityHttpTest.java) |
| Created | [src/test/java/com/policypulse/api/security/ServiceTokenProviderTest.java](../../policy-pulse-api/src/test/java/com/policypulse/api/security/ServiceTokenProviderTest.java) |
| Created | [src/test/java/com/policypulse/api/security/TestIdentity.java](../../policy-pulse-api/src/test/java/com/policypulse/api/security/TestIdentity.java) |

## billing

Root: `D:\ReactApps\policy-pulse-billing-service`. Files: 12.

| Status | Relevant file path |
| --- | --- |
| Modified | [Dockerfile](../../policy-pulse-billing-service/Dockerfile) |
| Modified | [pom.xml](../../policy-pulse-billing-service/pom.xml) |
| Modified | [README.md](../../policy-pulse-billing-service/README.md) |
| Modified | [src/main/java/com/policypulse/billing/controller/PremiumPaymentController.java](../../policy-pulse-billing-service/src/main/java/com/policypulse/billing/controller/PremiumPaymentController.java) |
| Modified | [src/main/java/com/policypulse/billing/controller/StripeWebhookController.java](../../policy-pulse-billing-service/src/main/java/com/policypulse/billing/controller/StripeWebhookController.java) |
| Created | [src/main/java/com/policypulse/billing/security/JwtPolicy.java](../../policy-pulse-billing-service/src/main/java/com/policypulse/billing/security/JwtPolicy.java) |
| Created | [src/main/java/com/policypulse/billing/security/MethodSecurityConfiguration.java](../../policy-pulse-billing-service/src/main/java/com/policypulse/billing/security/MethodSecurityConfiguration.java) |
| Created | [src/main/java/com/policypulse/billing/security/SecurityConfiguration.java](../../policy-pulse-billing-service/src/main/java/com/policypulse/billing/security/SecurityConfiguration.java) |
| Modified | [src/main/resources/application.yml](../../policy-pulse-billing-service/src/main/resources/application.yml) |
| Created | [src/test/java/com/policypulse/billing/security/JwtPolicyTest.java](../../policy-pulse-billing-service/src/test/java/com/policypulse/billing/security/JwtPolicyTest.java) |
| Created | [src/test/java/com/policypulse/billing/security/SecurityHttpTest.java](../../policy-pulse-billing-service/src/test/java/com/policypulse/billing/security/SecurityHttpTest.java) |
| Created | [src/test/java/com/policypulse/billing/security/TestIdentity.java](../../policy-pulse-billing-service/src/test/java/com/policypulse/billing/security/TestIdentity.java) |

## customer

Root: `D:\ReactApps\policy-pulse-customer-service\policy-pulse-customer-service`. Files: 17.

| Status | Relevant file path |
| --- | --- |
| Modified | [Dockerfile](../../policy-pulse-customer-service/policy-pulse-customer-service/Dockerfile) |
| Modified | [pom.xml](../../policy-pulse-customer-service/policy-pulse-customer-service/pom.xml) |
| Modified | [README.md](../../policy-pulse-customer-service/policy-pulse-customer-service/README.md) |
| Modified | [src/main/java/com/policypulse/customer/client/PolicyServiceClient.java](../../policy-pulse-customer-service/policy-pulse-customer-service/src/main/java/com/policypulse/customer/client/PolicyServiceClient.java) |
| Modified | [src/main/java/com/policypulse/customer/exception/GraphqlExceptionHandler.java](../../policy-pulse-customer-service/policy-pulse-customer-service/src/main/java/com/policypulse/customer/exception/GraphqlExceptionHandler.java) |
| Modified | [src/main/java/com/policypulse/customer/graphql/CustomerGraphqlController.java](../../policy-pulse-customer-service/policy-pulse-customer-service/src/main/java/com/policypulse/customer/graphql/CustomerGraphqlController.java) |
| Created | [src/main/java/com/policypulse/customer/security/JwtPolicy.java](../../policy-pulse-customer-service/policy-pulse-customer-service/src/main/java/com/policypulse/customer/security/JwtPolicy.java) |
| Created | [src/main/java/com/policypulse/customer/security/MethodSecurityConfiguration.java](../../policy-pulse-customer-service/policy-pulse-customer-service/src/main/java/com/policypulse/customer/security/MethodSecurityConfiguration.java) |
| Created | [src/main/java/com/policypulse/customer/security/SecurityConfiguration.java](../../policy-pulse-customer-service/policy-pulse-customer-service/src/main/java/com/policypulse/customer/security/SecurityConfiguration.java) |
| Created | [src/main/java/com/policypulse/customer/security/ServiceTokenProvider.java](../../policy-pulse-customer-service/policy-pulse-customer-service/src/main/java/com/policypulse/customer/security/ServiceTokenProvider.java) |
| Modified | [src/main/resources/application.yml](../../policy-pulse-customer-service/policy-pulse-customer-service/src/main/resources/application.yml) |
| Modified | [src/test/java/com/policypulse/customer/client/PolicyServiceClientTest.java](../../policy-pulse-customer-service/policy-pulse-customer-service/src/test/java/com/policypulse/customer/client/PolicyServiceClientTest.java) |
| Modified | [src/test/java/com/policypulse/customer/graphql/CustomerGraphqlControllerTest.java](../../policy-pulse-customer-service/policy-pulse-customer-service/src/test/java/com/policypulse/customer/graphql/CustomerGraphqlControllerTest.java) |
| Created | [src/test/java/com/policypulse/customer/security/JwtPolicyTest.java](../../policy-pulse-customer-service/policy-pulse-customer-service/src/test/java/com/policypulse/customer/security/JwtPolicyTest.java) |
| Created | [src/test/java/com/policypulse/customer/security/SecurityHttpTest.java](../../policy-pulse-customer-service/policy-pulse-customer-service/src/test/java/com/policypulse/customer/security/SecurityHttpTest.java) |
| Created | [src/test/java/com/policypulse/customer/security/ServiceTokenProviderTest.java](../../policy-pulse-customer-service/policy-pulse-customer-service/src/test/java/com/policypulse/customer/security/ServiceTokenProviderTest.java) |
| Created | [src/test/java/com/policypulse/customer/security/TestIdentity.java](../../policy-pulse-customer-service/policy-pulse-customer-service/src/test/java/com/policypulse/customer/security/TestIdentity.java) |

## notification

Root: `D:\ReactApps\policy-pulse-notification-service`. Files: 37.

| Status | Relevant file path |
| --- | --- |
| Modified | [deploy/k8s/base/resources.json](../deploy/k8s/base/resources.json) |
| Modified | [deploy/k8s/release.example.json](../deploy/k8s/release.example.json) |
| Modified | [deploy/k8s/render.mjs](../deploy/k8s/render.mjs) |
| Modified | [deploy/k8s/render.test.mjs](../deploy/k8s/render.test.mjs) |
| Created | [deploy/local/compose.ai.example.yml](../deploy/local/compose.ai.example.yml) |
| Modified | [deploy/local/compose.yml](../deploy/local/compose.yml) |
| Created | [deploy/local/grpc-status-smoke.ps1](../deploy/local/grpc-status-smoke.ps1) |
| Created | [deploy/local/GrpcStatusSmoke.java](../deploy/local/GrpcStatusSmoke.java) |
| Modified | [deploy/local/init-env.ps1](../deploy/local/init-env.ps1) |
| Created | [deploy/local/keycloak/policy-pulse-realm.json](../deploy/local/keycloak/policy-pulse-realm.json) |
| Modified | [deploy/local/README.md](../deploy/local/README.md) |
| Modified | [deploy/local/smoke.py](../deploy/local/smoke.py) |
| Created | [deploy/local/upgrade-local-security.mjs](../deploy/local/upgrade-local-security.mjs) |
| Created | [deploy/local/verify-machine-auth.mjs](../deploy/local/verify-machine-auth.mjs) |
| Modified | [deploy/observability/monitoring.yaml](../deploy/observability/monitoring.yaml) |
| Modified | [deploy/observability/README.md](../deploy/observability/README.md) |
| Modified | [deploy/README.md](../deploy/README.md) |
| Modified | [Dockerfile](../Dockerfile) |
| Created | [docs/AI-LIVE-TEST.md](AI-LIVE-TEST.md) |
| Created | [docs/SECURITY-CHANGES.md](SECURITY-CHANGES.md) |
| Created | [docs/SECURITY-IMAGE-FINDINGS-2026-10-29.md](SECURITY-IMAGE-FINDINGS-2026-10-29.md) |
| Created | [docs/SECURITY-VERIFICATION-2026-10-29.md](SECURITY-VERIFICATION-2026-10-29.md) |
| Created | [docs/SECURITY.md](SECURITY.md) |
| Modified | [pom.xml](../pom.xml) |
| Modified | [README.md](../README.md) |
| Modified | [src/main/java/com/policypulse/notification/api/NotificationController.java](../src/main/java/com/policypulse/notification/api/NotificationController.java) |
| Modified | [src/main/java/com/policypulse/notification/client/customer/CustomerServiceClient.java](../src/main/java/com/policypulse/notification/client/customer/CustomerServiceClient.java) |
| Created | [src/main/java/com/policypulse/notification/security/JwtPolicy.java](../src/main/java/com/policypulse/notification/security/JwtPolicy.java) |
| Created | [src/main/java/com/policypulse/notification/security/SecurityConfiguration.java](../src/main/java/com/policypulse/notification/security/SecurityConfiguration.java) |
| Created | [src/main/java/com/policypulse/notification/security/ServiceTokenProvider.java](../src/main/java/com/policypulse/notification/security/ServiceTokenProvider.java) |
| Modified | [src/main/resources/application.yml](../src/main/resources/application.yml) |
| Modified | [src/test/java/com/policypulse/notification/client/customer/CustomerServiceClientTest.java](../src/test/java/com/policypulse/notification/client/customer/CustomerServiceClientTest.java) |
| Modified | [src/test/java/com/policypulse/notification/PolicyPulseNotificationServiceApplicationTests.java](../src/test/java/com/policypulse/notification/PolicyPulseNotificationServiceApplicationTests.java) |
| Created | [src/test/java/com/policypulse/notification/security/JwtPolicyTest.java](../src/test/java/com/policypulse/notification/security/JwtPolicyTest.java) |
| Created | [src/test/java/com/policypulse/notification/security/SecurityHttpTest.java](../src/test/java/com/policypulse/notification/security/SecurityHttpTest.java) |
| Created | [src/test/java/com/policypulse/notification/security/ServiceTokenProviderTest.java](../src/test/java/com/policypulse/notification/security/ServiceTokenProviderTest.java) |
| Created | [src/test/java/com/policypulse/notification/security/TestIdentity.java](../src/test/java/com/policypulse/notification/security/TestIdentity.java) |

## ui

Root: `D:\ReactApps\policy-pulse-ui`. Files: 29.

| Status | Relevant file path |
| --- | --- |
| Modified | [.env.example](../../policy-pulse-ui/.env.example) |
| Modified | [Dockerfile](../../policy-pulse-ui/Dockerfile) |
| Modified | [index.html](../../policy-pulse-ui/index.html) |
| Created | [nginx/40-auth-config.sh](../../policy-pulse-ui/nginx/40-auth-config.sh) |
| Modified | [nginx/default.conf.template](../../policy-pulse-ui/nginx/default.conf.template) |
| Modified | [package-lock.json](../../policy-pulse-ui/package-lock.json) |
| Modified | [package.json](../../policy-pulse-ui/package.json) |
| Created | [public/auth-config.js](../../policy-pulse-ui/public/auth-config.js) |
| Modified | [README.md](../../policy-pulse-ui/README.md) |
| Modified | [src/api/http.ts](../../policy-pulse-ui/src/api/http.ts) |
| Modified | [src/App.tsx](../../policy-pulse-ui/src/App.tsx) |
| Created | [src/auth/AuthBoundary.tsx](../../policy-pulse-ui/src/auth/AuthBoundary.tsx) |
| Created | [src/auth/permissions.ts](../../policy-pulse-ui/src/auth/permissions.ts) |
| Created | [src/auth/runtime.ts](../../policy-pulse-ui/src/auth/runtime.ts) |
| Created | [src/auth/session.ts](../../policy-pulse-ui/src/auth/session.ts) |
| Created | [src/auth/transport.ts](../../policy-pulse-ui/src/auth/transport.ts) |
| Created | [src/auth/useAuth.ts](../../policy-pulse-ui/src/auth/useAuth.ts) |
| Modified | [src/main.tsx](../../policy-pulse-ui/src/main.tsx) |
| Modified | [src/pages/BillingPage.tsx](../../policy-pulse-ui/src/pages/BillingPage.tsx) |
| Modified | [src/pages/CustomersPage.tsx](../../policy-pulse-ui/src/pages/CustomersPage.tsx) |
| Modified | [src/pages/NotificationsPage.tsx](../../policy-pulse-ui/src/pages/NotificationsPage.tsx) |
| Modified | [src/pages/PoliciesPage.tsx](../../policy-pulse-ui/src/pages/PoliciesPage.tsx) |
| Created | [tests/auth.test.mjs](../../policy-pulse-ui/tests/auth.test.mjs) |
| Modified | [tests/browser-smoke.mjs](../../policy-pulse-ui/tests/browser-smoke.mjs) |
| Modified | [tests/browser-stack-smoke.mjs](../../policy-pulse-ui/tests/browser-stack-smoke.mjs) |
| Modified | [tests/gateway-smoke.mjs](../../policy-pulse-ui/tests/gateway-smoke.mjs) |
| Modified | [tests/graphql.test.mjs](../../policy-pulse-ui/tests/graphql.test.mjs) |
| Modified | [tests/http.test.mjs](../../policy-pulse-ui/tests/http.test.mjs) |
| Created | [tests/local-credentials.mjs](../../policy-pulse-ui/tests/local-credentials.mjs) |

Local generated secrets are stored only in ignored Notification `deploy/local/.env`; values are not included. Raw logs, scans, generated probe classes and browser artifacts remain ignored. No code was committed or pushed.
