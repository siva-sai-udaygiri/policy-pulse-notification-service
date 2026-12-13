import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { render } from './render.mjs';
function valid() {
  const release = JSON.parse(readFileSync(new URL('./release.example.json', import.meta.url), 'utf8'));
  release.policyRoleArn = 'arn:aws:iam::123456789012:role/policy-documents';
  release.runtime.S3_BUCKET_NAME = 'private-policy-documents';
  release.runtime.KAFKA_BOOTSTRAP_SERVERS = 'broker.example.internal:9096';
  release.runtime.REDIS_HOST = 'redis.example.internal';
  for (const key of ['OIDC_ISSUER','OIDC_JWK_SET_URI','OIDC_TOKEN_URI','KEYCLOAK_URL','CORS_ALLOWED_ORIGINS']) release.runtime[key]=release.runtime[key].replace('REPLACE-','');
  return release;
}
test('renders five independently addressed deployments with private services and no secret data', () => {
  const items = render(valid()).items;
  assert.equal(items.filter(x => x.kind === 'Deployment').length, 5);
  assert.ok(items.filter(x => x.kind === 'Service').every(x => x.spec.type === 'ClusterIP'));
  assert.ok(!items.some(x => ['Secret', 'Namespace', 'Ingress'].includes(x.kind)));
  assert.ok(items.filter(x => x.kind === 'Deployment').every(x => x.spec.template.spec.containers[0].image.includes('@sha256:')));
});
test('rejects mutable tags, example placeholders, plaintext Kafka, secret injection and partial releases', () => {
  for (const change of [
    x => { x.images.ui = 'repository/ui:latest'; },
    x => { x.runtime.REDIS_HOST = 'REPLACE'; },
    x => { x.runtime.KAFKA_SECURITY_PROTOCOL = 'PLAINTEXT'; },
    x => { x.runtime.DB_PASSWORD = 'must-not-be-rendered'; },
    x => { delete x.images.ui; },
    x => { x.runtime.NOTIFICATION_DELIVERY_ENABLED = 'true'; },
    x => { x.runtime.POLICY_PULSE_MCP_ENABLED = 'true'; },
    x => { x.runtime.POLICY_PULSE_CHAT_ENABLED = 'invalid'; },
  ]) {
    const release = valid(); change(release); assert.throws(() => render(release));
  }
});

test('metrics are isolated from application ports and only allowed from trusted monitoring pods', () => {
  const items = render(valid()).items;
  const deployments = items.filter(x => x.kind === 'Deployment' && x.metadata.name !== 'ui');
  for (const deployment of deployments) {
    const c = deployment.spec.template.spec.containers[0];
    assert.equal(c.env.find(x => x.name === 'MANAGEMENT_SERVER_PORT').value, '9091');
    for (const probe of ['startupProbe', 'readinessProbe', 'livenessProbe']) assert.equal(c[probe].httpGet.port, 'management');
    const appService = items.find(x => x.kind === 'Service' && x.metadata.name === deployment.metadata.name);
    assert.ok(appService.spec.ports.every(p => p.port !== 9091));
  }
  assert.equal(items.filter(x => x.kind === 'Service' && x.metadata.labels?.['policy-pulse.io/metrics'] === 'true').length, 4);
  const ingress = items.find(x => x.metadata.name === 'allow-private-metrics').spec.ingress;
  assert.deepEqual(ingress[0].ports, [{ protocol: 'TCP', port: 9091 }]);
  assert.equal(ingress[0].from[0].namespaceSelector.matchLabels['kubernetes.io/metadata.name'], 'monitoring');
  assert.equal(ingress[0].from[0].podSelector.matchLabels['app.kubernetes.io/name'], 'prometheus');
});

test('AI remains opt-in and cross-service read calls have explicit network permissions', () => {
  const items = render(valid()).items;
  const config = items.find(x => x.kind === 'ConfigMap').data;
  assert.equal(config.POLICY_PULSE_INTELLIGENCE_ENABLED, 'false');
  assert.equal(config.POLICY_PULSE_MCP_ENABLED, 'false');
  assert.equal(config.POLICY_PULSE_CHAT_ENABLED, 'false');
  for (const name of ['policy-api', 'billing-service', 'customer-service', 'notification-service']) {
    const ingress = items.find(x => x.metadata.name === 'allow-' + name).spec.ingress;
    assert.ok(ingress[0].from.some(x => x.podSelector?.matchLabels?.['app.kubernetes.io/name'] === 'policy-api'));
  }
});

test('opt-in SSE MCP uses a single Policy replica to preserve process-local sessions', () => {
  const release = valid();
  release.runtime.POLICY_PULSE_INTELLIGENCE_ENABLED = 'true';
  release.runtime.POLICY_PULSE_MCP_ENABLED = 'true';
  const items = render(release).items;
  assert.equal(items.find(x => x.kind === 'Deployment' && x.metadata.name === 'policy-api').spec.replicas, 1);
  assert.ok(items.filter(x => x.kind === 'Deployment' && x.metadata.name !== 'policy-api').every(x => x.spec.replicas === 2));
});

test('identity configuration requires HTTPS, exact browser origins, and no embedded credentials', () => {
  for (const [key,value] of [['OIDC_ISSUER','http://login.example/realms/policy-pulse'],['OIDC_TOKEN_URI','https://secret:password@login.example/token'],['CORS_ALLOWED_ORIGINS','*'],['CORS_ALLOWED_ORIGINS','https://ui.example/path']]) {
    const release=valid(); release.runtime[key]=value; assert.throws(()=>render(release));
  }
  const items=render(valid()).items;
  const ui=items.find(r=>r.kind==='Deployment'&&r.metadata.name==='ui');
  assert.equal(ui.spec.template.spec.containers[0].env.find(e=>e.name==='KEYCLOAK_URL').valueFrom.configMapKeyRef.key,'KEYCLOAK_URL');
});
