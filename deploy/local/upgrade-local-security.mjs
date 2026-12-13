// Upgrade the existing local realm without resetting users, passwords, or business data.
import {readFile} from 'node:fs/promises';
const env=Object.fromEntries((await readFile(new URL('./.env',import.meta.url),'utf8')).split(/\r?\n/).filter(l=>/^[A-Z][A-Z0-9_]*=/.test(l)).map(l=>[l.slice(0,l.indexOf('=')),l.slice(l.indexOf('=')+1)]));
const realm=JSON.parse(await readFile(new URL('./keycloak/policy-pulse-realm.json',import.meta.url),'utf8'));
const base='http://localhost:8180';
const login=await fetch(base+'/realms/master/protocol/openid-connect/token',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:new URLSearchParams({client_id:'admin-cli',grant_type:'password',username:'bootstrap-admin',password:env.KEYCLOAK_ADMIN_PASSWORD}),signal:AbortSignal.timeout(15000)});
if(!login.ok) throw new Error('Local Keycloak administration failed: HTTP '+login.status);
const {access_token}=await login.json();
async function admin(path,method='GET',body,allowMissing=false) {
 const response=await fetch(base+'/admin/realms/policy-pulse/'+path,{method,headers:{Authorization:'Bearer '+access_token,'Content-Type':'application/json'},body:body?JSON.stringify(body):undefined,signal:AbortSignal.timeout(15000)});
 if(allowMissing&&response.status===404) return null;
 if(!response.ok) throw new Error('Realm upgrade failed: '+method+' '+path+' HTTP '+response.status);
 return response.status===204||response.status===201?null:response.json();
}
const roleName='SERVICE_METRICS_READ';
let role=await admin('roles/'+roleName,'GET',undefined,true);
if(!role) {await admin('roles','POST',{name:roleName});role=await admin('roles/'+roleName);}
const desired=realm.clients.find(c=>c.clientId==='policy-pulse-monitoring');
if(!desired||!env.MONITORING_CLIENT_SECRET) throw new Error('Run updated init-env.ps1 first');
let [client]=await admin('clients?clientId=policy-pulse-monitoring');
if(!client) {await admin('clients','POST',{...desired,secret:env.MONITORING_CLIENT_SECRET});[client]=await admin('clients?clientId=policy-pulse-monitoring');}
const serviceAccount=await admin('clients/'+client.id+'/service-account-user');
await admin('users/'+serviceAccount.id+'/role-mappings/realm','POST',[role]);
await admin('clients/'+client.id+'/scope-mappings/realm','POST',[role]);
const basic=(await admin('client-scopes')).find(scope=>scope.name==='basic');
if(!basic) throw new Error('Keycloak standard basic scope is missing');
for(const configured of realm.clients) {
 const [existing]=await admin('clients?clientId='+encodeURIComponent(configured.clientId));
 if(!existing) throw new Error('Expected local client missing: '+configured.clientId);
 await admin('clients/'+existing.id+'/default-client-scopes/'+basic.id,'PUT');
}
console.log('Local realm upgraded: standard subject scope and metrics-only machine identity; existing users and passwords preserved.');
