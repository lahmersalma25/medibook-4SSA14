// Exécuter sur une pile de démonstration isolée, avec les comptes du realm MediBook.
import assert from 'node:assert/strict';
import { setTimeout as pause } from 'node:timers/promises';

const gateway = 'http://127.0.0.1:8085';
async function jeton(username) {
  const res = await fetch('http://127.0.0.1:8099/realms/medibook/protocol/openid-connect/token', {
    method: 'POST', body: new URLSearchParams({ grant_type: 'password',
      client_id: 'medibook-frontend', username, password: 'password' })
  });
  assert.equal(res.status, 200, 'Connexion ' + username + ' : ' + res.status);
  return (await res.json()).access_token;
}

async function api(token, method, path, body, codes = [200]) {
  const res = await fetch(gateway + '/api/' + path, {
    method, headers: { Authorization: 'Bearer ' + token, 'Content-Type': 'application/json' },
    body: body && JSON.stringify(body), signal: AbortSignal.timeout(20000)
  });
  const texte = await res.text();
  assert.ok(codes.includes(res.status), method + ' ' + path + ' ' + res.status + ' ' + texte.slice(0,300));
  return { status: res.status, data: texte && JSON.parse(texte) };
}

async function attendre(test, secondes = 30) {
  for (let i = 0; i < secondes; i++) {
    if (await test()) return;
    await pause(1000);
  }
  throw new Error('Délai dépassé pour ' + test);
}

const [med, patient, autre, admin] = await Promise.all(['dr.bensalah','patient1','patient2','admin1'].map(jeton));
const reserver = (id, token = patient, codes = [201]) =>
  api(token, 'POST', 'rendezvous', { disponibiliteId: id, motif: 'Contrôle de démonstration' }, codes);
const changer = (id, statut, token = med) =>
  api(token, 'PATCH', 'rendezvous/' + id + '/statut', { statut });
const lire = async id => (await api(admin,'GET','rendezvous/' + id)).data.statut;
if (process.argv.includes('--panne')) {
  await reserver(1, patient, [503]);
  console.log('OK Médecins indisponible, réponse 503');
  process.exit(0);
}
const moi = (await api(med, 'GET', 'medecins/moi')).data;
const chemin = 'medecins/' + moi.id + '/disponibilites';
const libres = (await api(med,'GET',chemin)).data.filter(c => c.statut === 'LIBRE' && c.date > new Date().toISOString().slice(0,10));
assert.ok(libres.length >= 3, 'Prévoir trois disponibilités futures');
const id = libres[0].id;
const essais = await Promise.all([reserver(id, patient, [201,409]), reserver(id, patient, [201,409])]);
assert.deepEqual(essais.map(x => x.status).sort(), [201,409]);
const rdv = essais.find(x => x.status === 201).data;
assert.equal(rdv.patientId, 501);
assert.equal(rdv.medecinId, moi.id);
await api(autre,'GET','rendezvous/' + rdv.id, undefined, [403]);
console.log('OK réservation simultanée, conflit et accès patient');
await changer(rdv.id, 'ANNULE', patient);
await attendre(async () => (await api(med,'GET','disponibilites/' + id)).data.statut === 'LIBRE');
console.log('OK annulation et libération');
const bloque = (await reserver(libres[1].id)).data;
await api(med,'PATCH','disponibilites/' + libres[1].id + '/statut', {statut:'BLOQUEE',motif:'Indisponible'});
await attendre(async () => (await lire(bloque.id)) === 'ANNULE');
console.log('OK créneau bloqué par le médecin');
if (process.argv.includes('--fermeture')) {
  const ferme = (await reserver(libres[2].id, autre)).data;
  const statut = actif => api(admin,'PATCH','utilisateurs/502/statut',{actif});
  try {
    await statut(false);
    await attendre(async () => (await lire(ferme.id)) === 'ANNULE');
    console.log('OK désactivation du patient de démonstration');
  } finally { await statut(true); }
}
if (process.argv.includes('--suivi')) {
  await api(med,'POST','dossiers-patients',{patientId:501,groupeSanguin:'A+'},[200,201,409]);
  const dossier = (await api(med,'GET','dossiers-patients/patient/501')).data;
  const debut = new Date(Date.now() + 90000);
  const fin = new Date(+debut + 6*60000);
  // Les services tournent à l'heure de Tunis (TZ dans docker-compose.yml), quel que soit le fuseau de ce poste
  const local = d => d.toLocaleString('sv-SE', { timeZone: 'Africa/Tunis' });
  const heure = d => local(d).slice(11,19);
  const c = (await api(med,'POST',chemin,{date:local(debut).slice(0,10),
    heureDebut:heure(debut),heureFin:heure(fin)},[200,201])).data;
  const consultation = (await reserver(c.id)).data;
  await changer(consultation.id,'CONFIRME');
  await pause(Math.max(0, +debut - Date.now() + 2000));
  await changer(consultation.id,'TERMINE',await jeton('dr.bensalah'));
  const suivi = 'dossiers-patients/' + dossier.id + '/suivis-rendez-vous';
  const nouveau = await jeton('dr.bensalah');
  await attendre(async () => (await api(nouveau,'GET',suivi)).data.some(s => s.rendezVousId === consultation.id));
  console.log('OK suivi du rendez-vous terminé', consultation.id);
}
