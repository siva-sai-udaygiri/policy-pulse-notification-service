# Operational visibility

All four Java services expose Micrometer Prometheus metrics. Kubernetes sets `MANAGEMENT_SERVER_PORT=9091`, serves health probes on that port, and creates four separate `*-metrics` ClusterIP Services. The web UI proxies only application APIs. The metrics NetworkPolicy admits port 9091 only from pods labelled `app.kubernetes.io/name=prometheus` in the `monitoring` namespace. The CNI must enforce NetworkPolicy; the EKS Terraform module enables VPC CNI network policy.

Metrics require OAuth2 authentication. Provision confidential client policy-pulse-monitoring with SERVICE_METRICS_READ and all four service audiences in the deployed identity provider. Store its client ID and secret in Kubernetes Secret policy-pulse-monitoring-oauth in namespace policy-pulse, with keys client-id and client-secret, using the platform secret store. Replace the REPLACE-login.example tokenUrl in monitoring.yaml with the real HTTPS token endpoint before validation or application. Prometheus uses Client Credentials and renews tokens; the metrics identity cannot access business APIs or other management endpoints. Local endpoint access is tested separately from a live Operator scrape.

Install or use an existing Prometheus Operator first. Configure the Prometheus resource's `serviceMonitorNamespaceSelector` and `ruleNamespaceSelector` to select `policy-pulse`, and its `serviceMonitorSelector` and `ruleSelector` to select `app.kubernetes.io/part-of=policy-pulse`. Check the actual Prometheus pod labels against the NetworkPolicy. Then, with the explicitly selected Policy Pulse context:

```powershell
kubectl --context $PolicyPulseContext apply --dry-run=server -f deploy/observability/monitoring.yaml
kubectl --context $PolicyPulseContext apply -f deploy/observability/monitoring.yaml
```

`monitoring.yaml` discovers the four management Services and alerts for complete service unavailability, sustained HTTP 5xx, mean HTTP latency, and heap pressure. Configure Alertmanager receivers in the platform secret store. No external messages or monitoring resources are created by local validation. Verify four jobs and all replicas in Prometheus Targets after deployment. A missing ServiceMonitor is not detectable by the service-down rule; use the monitoring platform's absent-target/configuration alerts too.

Useful dashboard queries:

| Signal | PromQL |
| --- | --- |
| Request rate | `sum by (job) (rate(http_server_requests_seconds_count{namespace="policy-pulse"}[5m]))` |
| Database pool use | `hikaricp_connections_active{namespace="policy-pulse"}` |
| JVM heap | `sum by (job) (jvm_memory_used_bytes{namespace="policy-pulse",area="heap"})` |
| Process CPU | `process_cpu_usage{namespace="policy-pulse"}` |

Application logs go to stdout/stderr. Use your platform collector (for example Fluent Bit to CloudWatch) with namespace/service/pod labels, bounded retention, and restricted access. Terraform enables EKS API/audit/authenticator logs with 30-day retention, plus PostgreSQL/upgrade logs. It does not install a log collector or claim distributed tracing is configured. Never log provider tokens, AI prompts, document bodies, payment keys, or unmasked customer contact data.

Monitor Kafka consumer lag, under-replicated partitions, and `.DLT` topic growth using the managed broker's monitoring/exporter. Monitor RDS storage/connections and Redis eviction/memory using their platform metrics. Those exporters depend on the selected external Kafka/Redis deployment and are not fabricated by the application. Notification history and the read-only `notificationStatus` tool provide delivery status; a permanently failed delivery requires review before an authorized retry. Preserve event IDs during replay so existing uniqueness protections remain effective.

Reference: [Prometheus Operator selectors and API](https://prometheus-operator.dev/docs/api-reference/api/), [AWS VPC CNI network policy](https://docs.aws.amazon.com/eks/latest/userguide/cni-network-policy-configure.html).
