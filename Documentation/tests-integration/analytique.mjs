// Vérifie sur la pile réelle le parcours complet : réservation → RabbitMQ → microservice Analytique → GraphQL.
// Usage : node Documentation/tests-integration/analytique.mjs   (comptes de démonstration, environ 15 secondes)
const GW = 'http://localhost:8085', KC = 'http://localhost:8099';
let ok = 0, ko = 0;
const verif = (lib, cond, detail = '') => { cond ? ok++ : ko++; console.log(`${cond ? 'OK   ' : 'ÉCHEC'} ${lib}${detail !== '' ? ' — ' + detail : ''}`); };
const pause = (ms) => new Promise((r) => setTimeout(r, ms));

async function jeton(username) {
  const r = await fetch(`${KC}/realms/medibook/protocol/openid-connect/token`, {
    method: 'POST', body: new URLSearchParams({ grant_type: 'password', client_id: 'medibook-frontend', username, password: 'password' }) });
  return (await r.json()).access_token;
}
async function api(methode, chemin, tok, corps) {
  const r = await fetch(GW + chemin, { method: methode, signal: AbortSignal.timeout(20000), body: corps && JSON.stringify(corps),
    headers: { 'Content-Type': 'application/json', ...(tok && { Authorization: 'Bearer ' + tok }) } });
  const t = await r.text();
  return { s: r.status, j: t.startsWith('{') || t.startsWith('[') ? JSON.parse(t) : null };
}
const graphql = (tok, query) => api('POST', '/api/analytique/graphql', tok, { query });

const [admin, med, patient] = await Promise.all(['admin1', 'dr.bensalah', 'patient1'].map(jeton));
console.log('--- Droits ---');
const simple = '{ tableauDeBord { totaux { rendezVous } } }';
verif('401 sans jeton', (await graphql(null, simple)).s === 401);
verif('403 pour un patient', (await graphql(patient, simple)).s === 403);
const refus = await graphql(med, 'mutation { reprendreHistorique { rendezVous } }');
verif("Un médecin ne peut pas reprendre l'historique", refus.j?.errors?.[0]?.extensions?.classification === 'FORBIDDEN');

console.log('--- Reprise et indicateurs ---');
const reprise = await graphql(admin, 'mutation { reprendreHistorique { rendezVous } }');
verif("L'administrateur reprend l'historique", reprise.j?.data?.reprendreHistorique?.rendezVous > 0, JSON.stringify(reprise.j?.data ?? reprise.j));
const lire = async (tok) => (await graphql(tok, `{ tableauDeBord { medecinId totaux { rendezVous enAttente annules termines }
  parJour { jour } parMedecin { rendezVous praticien { nom } } recommandations { sujet constat } } }`)).j?.data?.tableauDeBord;
const avant = await lire(admin);
const moi = await lire(med);
const profil = (await api('GET', '/api/medecins/moi', med)).j;
verif('Un jour par ligne, sans trou', avant?.parJour.length === 61);
verif('Noms lus dans medecins-service', avant?.parMedecin.some((m) => m.praticien.nom === `Dr ${profil.prenom} ${profil.nom}`));
verif('Un médecin ne voit que ses chiffres', Number(moi?.medecinId) === profil.id && moi.parMedecin.length === 1 && moi.totaux.rendezVous < avant.totaux.rendezVous);
verif('Actions conseillées', avant?.recommandations.length > 0, avant?.recommandations.map((r) => r.constat).join(' ; '));

console.log('--- Événement RabbitMQ ---');
const jour = (n) => new Date(Date.now() + n * 864e5).toISOString().slice(0, 10);
const libre = (await api('GET', `/api/medecins/${profil.id}/disponibilites?du=${jour(1)}&au=${jour(20)}`, patient)).j.find((c) => c.statut === 'LIBRE');
const rdv = await api('POST', '/api/rendezvous', patient, { disponibiliteId: libre.id, motif: 'Contrôle automatique' });
verif('Réservation acceptée', rdv.s === 201);
const attendre = async (condition) => { for (let i = 0; i < 40; i++) { const t = await lire(admin); if (condition(t.totaux)) return true; await pause(250); } return false; };
verif('Compté sans nouvelle reprise', await attendre((t) => t.enAttente === avant.totaux.enAttente + 1));
await api('PATCH', `/api/rendezvous/${rdv.j.id}/statut`, patient, { statut: 'ANNULE' });
verif("L'annulation arrive aussi", await attendre((t) => t.annules === avant.totaux.annules + 1 && t.enAttente === avant.totaux.enAttente));
console.log(`TOTAL OK=${ok} ÉCHEC=${ko}`);
process.exitCode = ko ? 1 : 0;
