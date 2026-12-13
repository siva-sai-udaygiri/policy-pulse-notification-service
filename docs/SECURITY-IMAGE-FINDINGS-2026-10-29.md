# Image vulnerability findings — 2026-10-29

Fresh unsuppressed Trivy scans: **79 HIGH and 16 CRITICAL image/package occurrences**. All seven security gates failed. Fixed versions below are scanner metadata; upgrade compatibility and exploitability have not been established. No exceptions were created or extended. Raw reports, DB metadata and logs remain in ignored `target/security-verification-2026-10-29/scans`.

Vulnerability DB: 2026-10-29 13:09:46 UTC. Java DB: 2026-10-29 01:08:14 UTC. Scanner: 0.69.3. The final UI logging rebuild was rescanned.

## policy-pulse-api:local

Image ID: `sha256:770ed6ca230187618aa515660201d207abd2f7779f613483f5f01264f66be39d`. HIGH: 3; CRITICAL: 5.

| Severity | Package | CVE | Installed | Fixed version listed |
| --- | --- | --- | --- | --- |
| CRITICAL | brotli-libs | CVE-2026-111497 | 1.2.0-r1 | 1.2.1-r0 |
| HIGH | io.modelcontextprotocol.sdk:mcp-core | CVE-2026-35568 | 0.18.3 | 1.0.0 |
| CRITICAL | org.springframework:spring-webflux | CVE-2026-47890 | 6.2.19 | 7.0.9 |
| CRITICAL | org.springframework:spring-webflux | CVE-2026-47892 | 6.2.19 | 7.0.9 |
| CRITICAL | org.springframework:spring-webmvc | CVE-2026-47884 | 6.2.19 | 7.0.9 |
| CRITICAL | org.springframework:spring-webmvc | CVE-2026-47890 | 6.2.19 | 7.0.9 |
| HIGH | org.xerial.snappy:snappy-java | CVE-2026-108106 | 1.1.10.5 | 1.1.10.9 |
| HIGH | org.xerial.snappy:snappy-java | CVE-2026-93451 | 1.1.10.5 | 1.1.10.9 |

## policy-pulse-billing:local

Image ID: `sha256:79667da430d78935aec6ebd1f7ad64d5e8bbc8a0f0e9582e4babf8b8c70a1f4b`. HIGH: 2; CRITICAL: 1.

| Severity | Package | CVE | Installed | Fixed version listed |
| --- | --- | --- | --- | --- |
| CRITICAL | brotli-libs | CVE-2026-111497 | 1.2.0-r1 | 1.2.1-r0 |
| HIGH | org.xerial.snappy:snappy-java | CVE-2026-108106 | 1.1.10.7 | 1.1.10.9 |
| HIGH | org.xerial.snappy:snappy-java | CVE-2026-93451 | 1.1.10.7 | 1.1.10.9 |

## policy-pulse-customer:local

Image ID: `sha256:aae1271e54b92625e0a2a0520f3bf6fa9c8774e967427a09e39170cd432998d2`. HIGH: 1; CRITICAL: 1.

| Severity | Package | CVE | Installed | Fixed version listed |
| --- | --- | --- | --- | --- |
| CRITICAL | brotli-libs | CVE-2026-111497 | 1.2.0-r1 | 1.2.1-r0 |
| HIGH | com.google.guava:guava | CVE-2026-102554 | 32.1.2-jre | 33.7.2 |

## policy-pulse-notification:local

Image ID: `sha256:a376447ced6a63ca3f057257a7c0940b64865a098fb8d66f44e507eb60cf0e79`. HIGH: 3; CRITICAL: 1.

| Severity | Package | CVE | Installed | Fixed version listed |
| --- | --- | --- | --- | --- |
| CRITICAL | brotli-libs | CVE-2026-111497 | 1.2.0-r1 | 1.2.1-r0 |
| HIGH | com.google.guava:guava | CVE-2026-102554 | 33.6.0-android | 33.7.2 |
| HIGH | org.xerial.snappy:snappy-java | CVE-2026-108106 | 1.1.10.7 | 1.1.10.9 |
| HIGH | org.xerial.snappy:snappy-java | CVE-2026-93451 | 1.1.10.7 | 1.1.10.9 |

## policy-pulse-ui:local

Image ID: `sha256:231e333866f8933a222f23ebd5c3535a311ed1d998cf67cb7409428bfb3f79e6`. HIGH: 7; CRITICAL: 1.

| Severity | Package | CVE | Installed | Fixed version listed |
| --- | --- | --- | --- | --- |
| CRITICAL | brotli-libs | CVE-2026-111497 | 1.2.0-r1 | 1.2.1-r0 |
| HIGH | curl | CVE-2026-92392 | 8.22.0-r0 | 8.23.0-r0 |
| HIGH | libcurl | CVE-2026-92392 | 8.22.0-r0 | 8.23.0-r0 |
| HIGH | libexpat | CVE-2026-77214 | 2.8.5-r0 | 2.9.0-r0 |
| HIGH | libx11 | CVE-2026-88806 | 1.8.13-r0 | 1.8.14-r0 |
| HIGH | nginx | CVE-2026-15176 | 1.30.5-r1 | 1.30.6-r0 |
| HIGH | nginx | CVE-2026-93479 | 1.30.5-r1 | 1.30.6-r0 |
| HIGH | nginx | CVE-2026-97205 | 1.30.5-r1 | 1.30.6-r0 |

## apache/kafka:3.9.2

Image ID: `sha256:05b4616e0702ef2729327705d54ad6b50ea70b271c4b730fabd2320789fb7b02`. HIGH: 60; CRITICAL: 7.

| Severity | Package | CVE | Installed | Fixed version listed |
| --- | --- | --- | --- | --- |
| CRITICAL | brotli-libs | CVE-2026-111497 | 1.2.0-r0 | 1.2.1-r0 |
| CRITICAL | gnutls | CVE-2026-33845 | 3.8.11-r0 | 3.8.13-r0 |
| CRITICAL | gnutls | CVE-2026-42010 | 3.8.11-r0 | 3.8.13-r0 |
| HIGH | gnutls | CVE-2026-1584 | 3.8.11-r0 | 3.8.12-r0 |
| HIGH | gnutls | CVE-2026-33846 | 3.8.11-r0 | 3.8.13-r0 |
| HIGH | gnutls | CVE-2026-3833 | 3.8.11-r0 | 3.8.13-r0 |
| HIGH | gnutls | CVE-2026-42009 | 3.8.11-r0 | 3.8.13-r0 |
| CRITICAL | libcrypto3 | CVE-2026-31789 | 3.5.5-r0 | 3.5.6-r0 |
| HIGH | libcrypto3 | CVE-2026-14456 | 3.5.5-r0 | 3.5.8-r0 |
| HIGH | libcrypto3 | CVE-2026-28387 | 3.5.5-r0 | 3.5.6-r0 |
| HIGH | libcrypto3 | CVE-2026-28388 | 3.5.5-r0 | 3.5.6-r0 |
| HIGH | libcrypto3 | CVE-2026-28389 | 3.5.5-r0 | 3.5.6-r0 |
| HIGH | libcrypto3 | CVE-2026-28390 | 3.5.5-r0 | 3.5.6-r0 |
| HIGH | libcrypto3 | CVE-2026-45447 | 3.5.5-r0 | 3.5.7-r0 |
| HIGH | libexpat | CVE-2026-45186 | 2.7.4-r0 | 2.8.1-r0 |
| HIGH | libexpat | CVE-2026-66046 | 2.7.4-r0 | 2.8.4-r0 |
| HIGH | libexpat | CVE-2026-76641 | 2.7.4-r0 | 2.8.4-r0 |
| HIGH | libexpat | CVE-2026-76956 | 2.7.4-r0 | 2.8.4-r0 |
| HIGH | libexpat | CVE-2026-76957 | 2.7.4-r0 | 2.8.4-r0 |
| HIGH | libexpat | CVE-2026-77214 | 2.7.4-r0 | 2.9.0-r0 |
| HIGH | libexpat | CVE-2026-93990 | 2.7.4-r0 | 2.8.5-r0 |
| HIGH | libpng | CVE-2026-25646 | 1.6.54-r0 | 1.6.55-r0 |
| CRITICAL | libssl3 | CVE-2026-31789 | 3.5.5-r0 | 3.5.6-r0 |
| HIGH | libssl3 | CVE-2026-14456 | 3.5.5-r0 | 3.5.8-r0 |
| HIGH | libssl3 | CVE-2026-28387 | 3.5.5-r0 | 3.5.6-r0 |
| HIGH | libssl3 | CVE-2026-28388 | 3.5.5-r0 | 3.5.6-r0 |
| HIGH | libssl3 | CVE-2026-28389 | 3.5.5-r0 | 3.5.6-r0 |
| HIGH | libssl3 | CVE-2026-28390 | 3.5.5-r0 | 3.5.6-r0 |
| HIGH | libssl3 | CVE-2026-45447 | 3.5.5-r0 | 3.5.7-r0 |
| HIGH | musl | CVE-2026-40200 | 1.2.5-r21 | 1.2.5-r23 |
| HIGH | musl-utils | CVE-2026-40200 | 1.2.5-r21 | 1.2.5-r23 |
| CRITICAL | openssl | CVE-2026-31789 | 3.5.5-r0 | 3.5.6-r0 |
| HIGH | openssl | CVE-2026-14456 | 3.5.5-r0 | 3.5.8-r0 |
| HIGH | openssl | CVE-2026-28387 | 3.5.5-r0 | 3.5.6-r0 |
| HIGH | openssl | CVE-2026-28388 | 3.5.5-r0 | 3.5.6-r0 |
| HIGH | openssl | CVE-2026-28389 | 3.5.5-r0 | 3.5.6-r0 |
| HIGH | openssl | CVE-2026-28390 | 3.5.5-r0 | 3.5.6-r0 |
| HIGH | openssl | CVE-2026-45447 | 3.5.5-r0 | 3.5.7-r0 |
| HIGH | p11-kit | CVE-2026-2100 | 0.25.5-r2 | 0.26.2-r0 |
| HIGH | p11-kit-trust | CVE-2026-2100 | 0.25.5-r2 | 0.26.2-r0 |
| HIGH | sqlite-libs | CVE-2026-11822 | 3.51.2-r0 | 3.53.4-r0 |
| HIGH | sqlite-libs | CVE-2026-11824 | 3.51.2-r0 | 3.53.4-r0 |
| HIGH | zlib | CVE-2026-22184 | 1.3.1-r2 | 1.3.2-r0 |
| HIGH | at.yawk.lz4:lz4-java | CVE-2026-106451 | 1.10.1 | 1.11.4 |
| HIGH | com.fasterxml.jackson.core:jackson-core | CVE-2026-68494 | 2.16.2 | 2.18.8, 2.21.4 |
| HIGH | com.fasterxml.jackson.core:jackson-core | CVE-2026-89425 | 2.16.2 | 2.21.7, 2.22.3, 2.18.11 |
| HIGH | com.fasterxml.jackson.core:jackson-databind | CVE-2026-54512 | 2.16.2 | 2.18.8, 3.1.4, 2.21.4 |
| HIGH | com.fasterxml.jackson.core:jackson-databind | CVE-2026-54513 | 2.16.2 | 2.18.8, 2.21.4, 3.1.4 |
| HIGH | com.fasterxml.jackson.core:jackson-databind | CVE-2026-68497 | 2.16.2 | 2.18.10, 2.21.6, 2.22.2 |
| HIGH | com.fasterxml.jackson.core:jackson-databind | CVE-2026-91776 | 2.16.2 | 2.18.11, 2.21.7, 2.22.3 |
| HIGH | com.fasterxml.jackson.core:jackson-databind | CVE-2026-91777 | 2.16.2 | 2.21.7, 2.18.11, 2.22.3 |
| HIGH | io.netty:netty-codec | CVE-2026-42583 | 4.1.125.Final | 4.1.133.Final |
| HIGH | io.netty:netty-codec | CVE-2026-59901 | 4.1.125.Final | 4.1.136.Final |
| CRITICAL | io.netty:netty-handler | CVE-2026-75595 | 4.1.125.Final | 4.2.17.Final, 4.1.137.Final |
| HIGH | io.netty:netty-handler | CVE-2026-44249 | 4.1.125.Final | 4.2.15.Final, 4.1.135.Final |
| HIGH | io.netty:netty-handler | CVE-2026-45416 | 4.1.125.Final | 4.2.15.Final, 4.1.135.Final |
| HIGH | io.netty:netty-handler | CVE-2026-50010 | 4.1.125.Final | 4.2.15.Final, 4.1.135.Final |
| HIGH | org.apache.zookeeper:zookeeper | CVE-2026-24281 | 3.8.4 | 3.8.6, 3.9.5 |
| HIGH | org.apache.zookeeper:zookeeper | CVE-2026-24308 | 3.8.4 | 3.9.5, 3.8.6 |
| HIGH | org.codehaus.plexus:plexus-utils | CVE-2025-67030 | 3.5.1 | 4.0.3, 3.6.1 |
| HIGH | org.eclipse.jetty:jetty-http | CVE-2026-2332 | 9.4.57.v20241219 | 12.1.7, 12.0.33, 11.0.29, 10.0.28, 9.4.60 |
| HIGH | org.eclipse.jetty:jetty-security | CVE-2026-10050 | 9.4.57.v20241219 | 9.4.63, 10.0.31, 11.0.31, 12.0.36, 12.1.10 |
| HIGH | org.jline:jline-builtins | CVE-2026-77422 | 3.25.1 | 4.3.1, 3.30.15 |
| HIGH | org.jline:jline-remote-telnet | CVE-2026-56740 | 3.25.1 | 4.2.1, 4.0.16, 3.30.14 |
| HIGH | org.jline:jline-remote-telnet | CVE-2026-56741 | 3.25.1 | 4.2.1, 4.0.16, 3.30.14 |
| HIGH | org.xerial.snappy:snappy-java | CVE-2026-108106 | 1.1.10.5 | 1.1.10.9 |
| HIGH | org.xerial.snappy:snappy-java | CVE-2026-93451 | 1.1.10.5 | 1.1.10.9 |

## quay.io/keycloak/keycloak:26.8.1

Image ID: `sha256:a78d6b79572168cb25886b80a8b5b8d4ed4390743e3eecb810538683e209dd6b`. HIGH: 3; CRITICAL: 0.

| Severity | Package | CVE | Installed | Fixed version listed |
| --- | --- | --- | --- | --- |
| HIGH | java-21-openjdk-headless | CVE-2026-91403 | 1:21.0.12.1.1-1.2.el9 | None listed |
| HIGH | java-21-openjdk-headless | CVE-2026-91415 | 1:21.0.12.1.1-1.2.el9 | None listed |
| HIGH | com.google.guava:guava | CVE-2026-102554 | 33.6.0-jre | 33.7.2 |

## Remaining remediation

OS/base-image patching and Java dependency updates require rebuilt images and affected regression tests. Policy Spring/MCP findings can require a compatible framework migration; do not force incompatible major dependency versions into the existing Boot/Spring AI line. Existing Policy applicability exceptions require reassessment after authorization changes. Kafka has both OS and Java findings. Two Keycloak OpenJDK findings have no listed fixed version. This inventory does not grant production security clearance.
