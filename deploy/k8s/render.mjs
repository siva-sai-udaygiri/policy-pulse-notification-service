import { readFileSync, writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

const services = ['policy-api', 'billing-service', 'customer-service', 'notification-service', 'ui'];
const fail = message => { throw new Error(message); };
export function render(release) {
  const manifest = JSON.parse(readFileSync(new URL('./base/resources.json', import.meta.url), 'utf8'));
  if (!release || Object.keys(release).some(k => !['images', 'runtime', 'policyRoleArn'].includes(k))) fail('Unknown release fields');
  if (!release.images || Object.keys(release.images).sort().join() !== [...services].sort().join()) fail('Provide exactly five service images');
  for (const [name, ref] of Object.entries(release.images)) {
    if (typeof ref !== 'string' || !/^[0-9]{12}\.dkr\.ecr\.[a-z0-9-]+\.amazonaws\.com(?:\.cn)?\/[a-z0-9/_-]+@sha256:[a-f0-9]{64}$/.test(ref)) fail(name + ': require an immutable ECR digest');
  }
  if (!/^arn:aws(?:-us-gov|-cn)?:iam::[0-9]{12}:role\/[A-Za-z0-9_+=,.@/-]+$/.test(release.policyRoleArn || '')) fail('Provide the Policy IRSA role ARN');
  const config = manifest.items.find(x => x.kind === 'ConfigMap');
  if (!release.runtime || Object.keys(release.runtime).sort().join() !== Object.keys(config.data).sort().join()) fail('Runtime keys must exactly match release.example.json; put credentials in Kubernetes Secrets');
  for (const [key, value] of Object.entries(release.runtime)) {
    if (typeof value !== 'string' || !value.trim() || /REPLACE|localhost|127\.0\.0\.1|\n|\r/.test(value)) fail('Missing or invalid runtime value: ' + key);
  }
  if (JSON.stringify(release).includes('REPLACE')) fail('Replace all example placeholders');
  if (!['SASL_SSL', 'SSL'].includes(release.runtime.KAFKA_SECURITY_PROTOCOL)) fail('Kafka TLS is required');
  if (release.runtime.SPRING_DATA_REDIS_SSL_ENABLED !== 'true') fail('Redis TLS is required');
  if (!['sandbox', 'stripe'].includes(release.runtime.BILLING_GATEWAY_PROVIDER)) fail('Invalid Billing gateway');
  if (!['disabled', 'local', 'http', 'smtp'].includes(release.runtime.NOTIFICATION_PROVIDER_MODE)) fail('Invalid Notification mode');
  if (!['true', 'false'].includes(release.runtime.NOTIFICATION_DELIVERY_ENABLED)) fail('Delivery flag must be true or false');
  if (release.runtime.NOTIFICATION_PROVIDER_MODE === 'disabled' && release.runtime.NOTIFICATION_DELIVERY_ENABLED !== 'false') fail('Disabled provider requires disabled delivery worker');
  for (const flag of ['POLICY_PULSE_INTELLIGENCE_ENABLED', 'POLICY_PULSE_MCP_ENABLED', 'POLICY_PULSE_CHAT_ENABLED']) {
    if (!['true', 'false'].includes(release.runtime[flag])) fail('AI flags must be true or false: ' + flag);
  }
  if (release.runtime.POLICY_PULSE_INTELLIGENCE_ENABLED !== 'true' &&
      [release.runtime.POLICY_PULSE_MCP_ENABLED, release.runtime.POLICY_PULSE_CHAT_ENABLED].includes('true')) fail('MCP and chat require the intelligence feature');
  for (const key of ['OIDC_ISSUER','OIDC_JWK_SET_URI','OIDC_TOKEN_URI','KEYCLOAK_URL']) {
    let url;
    try { url = new URL(release.runtime[key]); } catch { fail('Invalid identity URL: ' + key); }
    if (url.protocol !== 'https:' || url.username || url.password || url.search || url.hash) fail('Identity URLs require HTTPS without credentials or query strings: ' + key);
  }
  for (const origin of release.runtime.CORS_ALLOWED_ORIGINS.split(',')) {
    let url;
    try { url = new URL(origin); } catch { fail('Invalid CORS origin'); }
    if (url.protocol !== 'https:' || url.origin !== origin) fail('CORS requires exact HTTPS origins');
  }
  config.data = release.runtime;
  for (const resource of manifest.items) {
    if (resource.kind === 'Deployment') {
      resource.spec.template.spec.containers[0].image = release.images[resource.metadata.name];
      // The initial SSE transport keeps its sessions in process memory.
      if (resource.metadata.name === 'policy-api' && release.runtime.POLICY_PULSE_MCP_ENABLED === 'true') resource.spec.replicas = 1;
    }
    if (resource.kind === 'ServiceAccount' && resource.metadata.name === 'policy-api') resource.metadata.annotations = { 'eks.amazonaws.com/role-arn': release.policyRoleArn };
  }
  return manifest;
}
if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const [, , input, output] = process.argv;
  if (!input || !output) fail('Usage: node deploy/k8s/render.mjs release.json rendered.json');
  writeFileSync(output, JSON.stringify(render(JSON.parse(readFileSync(input, 'utf8'))), null, 2) + '\n', { flag: 'w' });
}
