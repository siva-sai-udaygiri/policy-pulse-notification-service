// Real local Keycloak/client-credentials checks. Never logs tokens or secrets.
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
const lines=(await readFile(new URL('./.env',import.meta.url),'utf8')).split(/\r?\n/);
const env=Object.fromEntries(lines.filter(l=>/^[A-Z][A-Z0-9_]*=/.test(l)).map(l=>[l.slice(0,l.indexOf('=')),l.slice(l.indexOf('=')+1)]));
const tokenUrl='http://localhost:8180/realms/policy-pulse/protocol/openid-connect/token';
async function token(client,secret,expected=200) {
  const response=await fetch(tokenUrl,{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded',Authorization:'Basic '+Buffer.from(client+':'+secret).toString('base64')},body:'grant_type=client_credentials',signal:AbortSignal.timeout(15000)});
  assert.equal(response.status,expected,client+' client authentication');
  return expected===200?(await response.json()).access_token:undefined;
}
async function request(url,accessToken,method='GET',body) {
  return fetch(url,{method,headers:{...(accessToken?{Authorization:'Bearer '+accessToken}:{}),'Content-Type':'application/json'},body:body?JSON.stringify(body):undefined,signal:AbortSignal.timeout(15000)});
}
const customer=await token('policy-pulse-customer',env.CUSTOMER_CLIENT_SECRET);
const notification=await token('policy-pulse-notification',env.NOTIFICATION_CLIENT_SECRET);
const intelligence=await token('policy-pulse-intelligence',env.INTELLIGENCE_CLIENT_SECRET);
await token('policy-pulse-customer','deliberately-invalid',401);
for (const url of ['http://localhost:8080/api/policies','http://localhost:8081/api/payments?policyId=1','http://localhost:8083/api/notifications']) {
  assert.equal((await request(url)).status,401);
  assert.equal((await request(url,'invalid')).status,401);
}
assert.equal((await request('http://localhost:8082/graphql',undefined,'POST',{query:'{__typename}'})).status,401);
assert.ok([200,404].includes((await request('http://localhost:8080/api/policies/1',customer)).status));
assert.equal((await request('http://localhost:8080/api/policies',customer)).status,403);
assert.equal((await request('http://localhost:8080/api/policies/1',customer,'DELETE')).status,403);
assert.equal((await request('http://localhost:8081/api/payments/1',customer)).status,401,'Wrong audience');
const recipients=await request('http://localhost:8082/graphql',notification,'POST',{query:'{customersByPolicyId(policyId:1){id email phoneNumber preferences{emailNotifications smsNotifications}}}'});
assert.equal(recipients.status,200); assert.ok(!(await recipients.json()).errors);
const enumeration=await request('http://localhost:8082/graphql',notification,'POST',{query:'{customers(page:0,size:1){totalElements}}'});
assert.equal(enumeration.status,200); assert.ok((await enumeration.json()).errors.some(e=>e.extensions.code==='FORBIDDEN'));
for (const [port,path] of [[8080,'policies'],[8081,'payments'],[8083,'notifications']]) {
  assert.ok([200,404].includes((await request('http://localhost:'+port+'/api/'+path+'/1',intelligence)).status));
  assert.equal((await request('http://localhost:'+port+'/api/'+path+(port===8081?'?policyId=1':''),intelligence)).status,403);
}
for(const port of [8080,8081,8082,8083]) {
  const preflight=await fetch('http://localhost:'+port+(port===8082?'/graphql':'/api/'+({8080:'policies',8081:'payments',8083:'notifications'})[port]),{method:'OPTIONS',headers:{Origin:'https://untrusted.example','Access-Control-Request-Method':'POST','Access-Control-Request-Headers':'Authorization'},signal:AbortSignal.timeout(15000)});
  assert.equal(preflight.status,403,'Untrusted CORS origin');
}
const monitoring=await token('policy-pulse-monitoring',env.MONITORING_CLIENT_SECRET);
for(const port of [8080,8081,8082,8083]) {
 assert.equal((await request('http://localhost:'+port+'/actuator/prometheus',monitoring)).status,200,'Metrics machine access');
 const url='http://localhost:'+port+(port===8082?'/graphql':('/api/'+({8080:'policies',8081:'payments?policyId=1',8083:'notifications'})[port]));
 const response=await request(url,monitoring,port===8082?'POST':'GET',port===8082?{query:'{customers(page:0,size:1){totalElements}}'}:undefined);
 if(port===8082) {assert.equal(response.status,200);assert.ok((await response.json()).errors.some(e=>e.extensions.code==='FORBIDDEN'));}
 else assert.equal(response.status,403,'Metrics identity cannot access business data');
}
console.log('Machine authentication passed: metrics-only identity, all three clients, invalid secret, issuer/audience validation, denied writes/enumeration, GraphQL field access, anonymous/invalid JWTs, and CORS.');
