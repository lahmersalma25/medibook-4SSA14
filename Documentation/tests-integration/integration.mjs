// Intégration RÉELLE de dossiers-patients-service (Hiba) avec medecins-service (Salma), utilisateurs-service (Khalil)
// et rendezvous-service (Fatma), sur Docker. Rien n'est simulé :
// Keycloak, Gateway, Eureka, RabbitMQ, PostgreSQL et MySQL réels.
// Tous les services doivent être enregistrés dans Eureka.
// Usage : node integration.mjs            tous les contrôles
//         node integration.mjs --panne    ajoute l'arrêt puis le redémarrage de medecins-service
import { execSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const GW = 'http://localhost:8085', KC = 'http://localhost:8099';
let ok = 0, ko = 0;
const verif = (lib, cond, detail = '') => { cond ? ok++ : ko++; console.log(`${cond ? 'OK   ' : 'ÉCHEC'} ${lib}${detail ? ' — ' + detail : ''}`); };
const pause = (ms) => new Promise((r) => setTimeout(r, ms));
async function attendre(f, s = 20) { for (let i = 0; i < s; i++) { const v = await f().catch(() => null); if (v) return v; await pause(1000); } return null; }

async function jeton(username) {
  const r = await fetch(`${KC}/realms/medibook/protocol/openid-connect/token`, { method: 'POST',
    body: new URLSearchParams({ grant_type: 'password', client_id: 'medibook-frontend', username, password: 'password' }) });
  if (!r.ok) throw new Error(`jeton ${username} : ${r.status}`);
  return (await r.json()).access_token;
}
async function api(methode, chemin, tok, corps) {
  const r = await fetch(GW + chemin, { method: methode, body: corps && JSON.stringify(corps),
    headers: { ...(tok && { Authorization: 'Bearer ' + tok }), ...(corps && { 'Content-Type': 'application/json' }) } });
  const t = await r.text(); let j; try { j = JSON.parse(t); } catch { j = t; }
  return { s: r.status, j };
}
console.log('--- Un seul Keycloak et une seule Gateway pour les deux services ---');
const [med, patient, patient2, admin] = await Promise.all(['dr.bensalah', 'patient1', 'patient2', 'admin1'].map(jeton));
const moi = (await api('GET', '/api/medecins/moi', med)).j;
verif('Médecin connecté reconnu par medecins-service', moi.id > 0, `id ${moi.id}, ${moi.prenom} ${moi.nom}, ${moi.specialite?.libelle}`);
verif('Le même jeton ouvre les dossiers patients', (await api('GET', '/api/dossiers-patients', med)).s === 200);
verif('Sans jeton → 401', (await api('GET', '/api/dossiers-patients')).s === 401);
verif('ADMIN : médecins oui (200), dossiers médicaux non (403)',
  (await api('GET', '/api/medecins', admin)).s === 200 && (await api('GET', '/api/dossiers-patients', admin)).s === 403);
for (const s of ['medecins-service', 'dossiers-patients-service'])
  verif(`Documentation OpenAPI de ${s} via la Gateway`, (await api('GET', `/${s}/v3/api-docs`)).s === 200);

console.log('--- OpenFeign : dossiers-patients-service appelle le VRAI medecins-service ---');
let d = await api('POST', '/api/dossiers-patients', med, { patientId: 501, groupeSanguin: 'A+', allergies: 'Aucune (fictif)' });
if (d.s === 409) d = await api('GET', '/api/dossiers-patients/patient/501', med);
verif('Dossier du patient 501 créé ou déjà présent', [200, 201].includes(d.s), `statut ${d.s}`);
const id = d.j.id;
const inconnu = await api('POST', '/api/dossiers-patients', med, { patientId: 999999 });
verif('Patient inconnu du VRAI utilisateurs-service → 404', inconnu.s === 404, inconnu.j.message);
const comptes = (await api('GET', '/api/utilisateurs?role=ADMIN', admin)).j.content;
const pasPatient = await api('POST', '/api/dossiers-patients', med, { patientId: comptes[0].id });
verif('Compte ADMIN refusé comme patient', pasPatient.s === 400, pasPatient.j.message);
const consulter = (x) => api('POST', `/api/dossiers-patients/${id}/consultations`, med,
  { medecinId: moi.id, dateConsultation: '2026-12-29T10:30:00', motif: 'Contrôle (fictif)', ...x });
const nombre = async () => (await api('GET', `/api/dossiers-patients/${id}/consultations`, med)).j.length;
let avant = await nombre();
const c = await consulter({ diagnostic: 'Diagnostic fictif' });
verif('Médecin existant → consultation 201', c.s === 201, `statut ${c.s} ${c.s === 201 ? '' : JSON.stringify(c.j)}`);
let r = await consulter({ medecinId: 999999 });
verif('Médecin inconnu de medecins-service → 404', r.s === 404, r.j.message);
const autre = (await api('GET', '/api/medecins?size=100', admin)).j.content.find((m) => m.id !== moi.id);
await api('PATCH', `/api/medecins/${autre.id}/statut`, admin, { actif: false });
r = await consulter({ medecinId: autre.id });
await api('PATCH', `/api/medecins/${autre.id}/statut`, admin, { actif: true });
verif('Médecin désactivé par l\'ADMIN → consultation refusée 404', r.s === 404);
verif('Médecin réactivé ensuite', (await api('GET', `/api/medecins/${autre.id}`, med)).j.actif === true);
verif('Les refus n\'ont rien enregistré', (await nombre()) === avant + 1);
verif('Patient 501 lit sa consultation, patient 502 est refusé (403)',
  (await api('GET', `/api/consultations/${c.j.id}`, patient)).s === 200 && (await api('GET', `/api/consultations/${c.j.id}`, patient2)).s === 403);

console.log('--- Réservation réelle et suivi du patient ---');
const jour = n => new Date(Date.now() + n * 864e5).toISOString().slice(0, 10);
const creneaux = async () => (await api('GET', `/api/medecins/${moi.id}/disponibilites?du=${jour(1)}&au=${jour(20)}`, med)).j;
const libre = (await creneaux()).find(x => x.statut === 'LIBRE');
if (!libre) throw new Error('Prévoir un créneau libre dans les vingt prochains jours');
const reservation = await api('POST', '/api/rendezvous', patient, { disponibiliteId: libre.id, motif: 'Contrôle de démonstration' });
verif('Création du rendez-vous', reservation.s === 201);
if (reservation.s === 201) {
  const chemin = '/api/rendezvous/' + reservation.j.id + '/statut';
  const statut = async () => (await creneaux()).find(x => x.id === libre.id)?.statut;
  verif('Créneau réservé', (await statut()) === 'RESERVEE');
  verif('Annulation par le patient', (await api('PATCH', chemin, patient, { statut: 'ANNULE' })).s === 200);
  verif('Créneau libéré', !!(await attendre(async () => (await statut()) === 'LIBRE')));
}
if (process.env.RDV_TERMINE) {
  const RDV = Number(process.env.RDV_TERMINE);
  const suivi = async () => (await api('GET', `/api/dossiers-patients/${id}/suivis-rendez-vous`, med)).j.find(x => x.rendezVousId === RDV);
  verif('Suivi à documenter', (await attendre(suivi))?.statut === 'A_DOCUMENTER');
  r = await consulter({ rendezVousId: RDV });
  verif('Consultation liée au rendez-vous', r.s === 201 && (await suivi())?.statut === 'DOCUMENTE');
}
if (process.argv.includes('--panne')) {
  console.log('--- Panne : medecins-service arrêté ---');
  const compose = (x) => execSync(`docker compose ${x}`, { cwd: fileURLToPath(new URL('../../Backend', import.meta.url)), stdio: 'pipe' });
  avant = await nombre();
  compose('stop medecins-service');
  try {
    r = await consulter({});
    verif('Consultation refusée proprement (503 ou 504)', [503, 504].includes(r.s), `${r.s} ${r.j.message ?? r.j.detail}`);
    verif('Rien n\'a été enregistré', (await nombre()) === avant);
    verif('Les dossiers restent lisibles', (await api('GET', `/api/dossiers-patients/${id}`, patient)).s === 200);
  } finally { compose('start medecins-service'); }
  verif('Après redémarrage, l\'ajout remarche tout seul', !!(await attendre(async () => (await consulter({})).s === 201, 90)));
}
console.log(`TOTAL OK=${ok} ÉCHEC=${ko}`);
process.exitCode = ko ? 1 : 0;
