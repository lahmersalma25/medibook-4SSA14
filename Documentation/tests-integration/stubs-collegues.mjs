// SIMULATION (tests uniquement) : faux utilisateurs-service et rendezvous-service enregistrés dans Eureka.
// medecins-service n'est PAS simulé : c'est le vrai service de Salma.
// Ce n'est PAS le code des collègues : réponses fixes et fictives, aucun stockage.
import { createServer } from 'node:http';
const PORT = 9099, EUREKA = 'http://127.0.0.1:8761/eureka';
const HOTE = 'host.docker.internal'; // joignable depuis les conteneurs
const recus = [];
createServer((req, res) => {
  recus.push({ url: req.url, auth: (req.headers.authorization || '').slice(0, 15) });
  let m;
  if (req.url === '/_recus') { res.writeHead(200, {'Content-Type':'application/json'}); return res.end(JSON.stringify(recus)); }
  if ((m = req.url.match(/^\/api\/utilisateurs\/(\d+)$/))) {
    const id = +m[1]; const role = id === 1 ? 'MEDECIN' : 'PATIENT';
    res.writeHead(200, {'Content-Type':'application/json'}); return res.end(JSON.stringify({ id, role }));
  }
  if ((m = req.url.match(/^\/api\/rendezvous\/(\d+)$/)) && +m[1] >= 7001) { // tout numéro >= 7001 : rendez-vous fictif du patient 501
    res.writeHead(200, {"Content-Type":"application/json"});
    return res.end(JSON.stringify({ id: +m[1], patientId: 501, medecinId: 1, statut: "TERMINE" }));
  }
  res.writeHead(404, {'Content-Type':'application/json'}); res.end('{"message":"introuvable (stub)"}');
}).listen(PORT, '0.0.0.0', () => console.log('stubs sur ' + PORT));

const apps = ['UTILISATEURS-SERVICE', 'RENDEZVOUS-SERVICE'];
const inst = (app) => ({ instance: {
  instanceId: `${app.toLowerCase()}:stub`, hostName: HOTE, app, ipAddr: HOTE, status: 'UP',
  port: { $: PORT, '@enabled': 'true' }, securePort: { $: 443, '@enabled': 'false' },
  vipAddress: app.toLowerCase(), dataCenterInfo: { '@class': 'com.netflix.appinfo.InstanceInfo$DefaultDataCenterInfo', name: 'MyOwn' } } });
async function enregistrer() {
  for (const a of apps) {
    const r = await fetch(`${EUREKA}/apps/${a}`, { method: 'POST', headers: {'Content-Type':'application/json'}, body: JSON.stringify(inst(a)) });
    console.log('Eureka', a, r.status);
  }
}
async function battement() {
  for (const a of apps) {
    const r = await fetch(`${EUREKA}/apps/${a}/${a.toLowerCase()}:stub`, { method: 'PUT' }).catch(() => ({ status: 0 }));
    if (r.status === 404) await enregistrer();
  }
}
await enregistrer(); setInterval(battement, 10000);
