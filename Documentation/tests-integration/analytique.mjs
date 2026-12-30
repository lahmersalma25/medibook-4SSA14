// Test RÉEL sur Docker : rendez-vous et consultation → RabbitMQ → analytique-service → API via la Gateway.
// Usage : node analytique.mjs   (pile démarrée ; données fictives)
const GW = 'http://localhost:8085/api/', KC = 'http://localhost:8099/realms/medibook/protocol/openid-connect/token';
const RABBIT = 'http://localhost:15672/api/', invite = { Authorization: 'Basic ' + Buffer.from('guest:guest').toString('base64') };
let ok = 0, ko = 0;
const verif = (lib, cond, detail = '') => { cond ? ok++ : ko++; console.log(`${cond ? 'OK   ' : 'ÉCHEC'} ${lib}${detail !== '' ? ' — ' + detail : ''}`); };
const jeton = async (username) => (await (await fetch(KC, { method: 'POST', body: new URLSearchParams({
  grant_type: 'password', client_id: 'medibook-frontend', username, password: 'password' }) })).json()).access_token;
const api = async (tok, methode, chemin, corps) => {
  const r = await fetch(GW + chemin, { method: methode, body: corps && JSON.stringify(corps),
    headers: { 'Content-Type': 'application/json', ...(tok && { Authorization: 'Bearer ' + tok }) } });
  const t = await r.text();
  return { statut: r.status, corps: t ? JSON.parse(t) : null };
};
const [admin, med, patient] = await Promise.all(['admin1', 'dr.bensalah', 'patient1'].map(jeton));
const lire = async () => (await api(admin, 'GET', 'analytique/indicateurs')).corps;
const attendre = async (condition) => {
  let i;
  for (let n = 0; n < 15; n++) { i = await lire(); if (condition(i)) return i; await new Promise((r) => setTimeout(r, 1000)); }
  return i;
};

verif('Sans jeton → 401', (await api(null, 'GET', 'analytique/indicateurs')).statut === 401);
verif('PATIENT → 403', (await api(patient, 'GET', 'analytique/indicateurs')).statut === 403);
verif('MEDECIN → 403', (await api(med, 'GET', 'analytique/recommandations')).statut === 403);
verif('Période invalide → 400', (await api(admin, 'GET', 'analytique/indicateurs?jours=0')).statut === 400);
const avant = await lire();
verif('ADMIN → indicateurs', typeof avant?.rendezVous === 'number', `${avant?.rendezVous} rendez-vous`);

const moi = (await api(med, 'GET', 'medecins/moi')).corps;
const jour = (n) => new Date(Date.now() + n * 864e5).toISOString().slice(0, 10);
const libre = (await api(patient, 'GET', `medecins/${moi.id}/disponibilites?du=${jour(1)}&au=${jour(30)}`)).corps.find((c) => c.statut === 'LIBRE');
const rdv = await api(patient, 'POST', 'rendezvous', { disponibiliteId: libre.id, motif: 'Test analytique (fictif)' });
await api(patient, 'PATCH', `rendezvous/${rdv.corps.id}/statut`, { statut: 'ANNULE' });
let i = await attendre((x) => x.rendezVous === avant.rendezVous + 1 && x.annules === avant.annules + 1);
verif('Réservation puis annulation réelles comptées', i.rendezVous === avant.rendezVous + 1 && i.annules === avant.annules + 1, `${avant.annules} → ${i.annules} annulés`);

await api(med, 'POST', 'dossiers-patients', { patientId: 501, groupeSanguin: 'A+', allergies: 'Aucune (fictif)' }); // 409 s'il existe déjà
const dossier = (await api(med, 'GET', 'dossiers-patients/patient/501')).corps;
const c = await api(med, 'POST', `dossiers-patients/${dossier.id}/consultations`, { medecinId: moi.id,
  dateConsultation: '2026-12-01T10:00:00', motif: 'Test analytique (fictif)', diagnostic: 'Fictif', traitement: 'Aucun' });
i = await attendre((x) => x.consultations === avant.consultations + 1);
verif('Consultation réelle comptée', i.consultations === avant.consultations + 1, `statut ${c.statut}`);
if (c.corps?.id) await api(med, 'DELETE', `consultations/${c.corps.id}`);

const nombreDlq = async () => (await (await fetch(RABBIT + 'queues/%2F/analytique.dlq/get', { method: 'POST', headers: invite,
  body: JSON.stringify({ count: 100, ackmode: 'ack_requeue_true', encoding: 'auto' }) })).json()).length;
const publier = (payload) => fetch(RABBIT + 'exchanges/%2F/medibook.dossiers.exchange/publish', { method: 'POST', headers: invite,
  body: JSON.stringify({ routing_key: 'consultation.ajoutee', payload: JSON.stringify(payload), payload_encoding: 'string', properties: { content_type: 'application/json' } }) });
const dlq = await nombreDlq();
await publier({ eventId: 'incomplet' });
let apres = dlq;
for (let n = 0; n < 10 && apres === dlq; n++) { await new Promise((r) => setTimeout(r, 1000)); apres = await nombreDlq(); }
verif('Message invalide mis de côté dans analytique.dlq', apres === dlq + 1);

const conseils = (await api(admin, 'GET', 'analytique/recommandations')).corps;
verif('Au moins un conseil expliqué', conseils.length > 0 && conseils.every((x) => x.titre && x.explication), conseils[0]?.titre);
console.log(`TOTAL OK=${ok} ÉCHEC=${ko}`);
process.exit(ko ? 1 : 0);
