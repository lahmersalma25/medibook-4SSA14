// Remplit l'application avec des données FICTIVES pour la démonstration, uniquement par les API (via la Gateway).
// Usage : node donnees-demo.mjs   (relançable : ce qui existe déjà n'est pas recréé)
const GW = 'http://localhost:8085/api/', KC = 'http://localhost:8099/realms/medibook/protocol/openid-connect/token';
const MOT_DE_PASSE = 'password'; // comptes de démonstration, comme dans le realm

async function jeton(username) {
  const r = await fetch(KC, { method: 'POST', body: new URLSearchParams({
    grant_type: 'password', client_id: 'medibook-frontend', username, password: MOT_DE_PASSE }) });
  if (!r.ok) throw new Error(`Connexion ${username} : ${r.status}`);
  return (await r.json()).access_token;
}
async function api(tok, methode, chemin, corps, acceptes = []) {
  const r = await fetch(GW + chemin, { method: methode, body: corps && JSON.stringify(corps),
    headers: { Authorization: 'Bearer ' + tok, 'Content-Type': 'application/json' } });
  const t = await r.text();
  if (!r.ok && !acceptes.includes(r.status)) throw new Error(`${methode} ${chemin} : ${r.status} ${t.slice(0, 250)}`);
  return r.ok && t ? JSON.parse(t) : null;
}
const admin = await jeton('admin1'), med = await jeton('dr.bensalah');

// 1. Comptes (utilisateurs-service)
const comptes = async () => (await api(admin, 'GET', 'utilisateurs?size=100')).content;
const nouveaux = [
  ['Gharbi', 'Nour', 'nour.gharbi@medibook.tn', '+21698100101', 'PATIENT'],
  ['Mejri', 'Yassine', 'yassine.mejri@medibook.tn', '+21698100102', 'PATIENT'],
  ['Haddad', 'Mariem', 'mariem.haddad@medibook.tn', '+21698100103', 'PATIENT'],
  ['Chaabane', 'Hedi', 'hedi.chaabane@medibook.tn', '+21671100104', 'MEDECIN'],
  ['Mansouri', 'Ines', 'ines.mansouri@medibook.tn', '+21671100105', 'MEDECIN'],
];
let existants = await comptes();
for (const [nom, prenom, email, telephone, role] of nouveaux)
  if (!existants.some((u) => u.email === email))
    await api(admin, 'POST', 'utilisateurs', { nom, prenom, email, telephone, motDePasse: MOT_DE_PASSE, role });
existants = await comptes();
const compte = (email) => existants.find((u) => u.email === email);

// 2. Médecins et créneaux (medecins-service)
const jour = (n) => new Date(Date.now() + n * 864e5).toISOString().slice(0, 10);
const specialites = await api(admin, 'GET', 'specialites');
const medecins = async () => (await api(admin, 'GET', 'medecins?size=100')).content;
for (const [email, specialite, ville, tarif] of [
  ['hedi.chaabane@medibook.tn', 'Pédiatrie', 'Ariana', 50], ['ines.mansouri@medibook.tn', 'Dermatologie', 'Sousse', 70]]) {
  if ((await medecins()).some((m) => m.email === email)) continue;
  const u = compte(email);
  const m = await api(admin, 'POST', 'medecins', { utilisateurId: u.keycloakId, nom: u.nom, prenom: u.prenom, email,
    telephone: u.telephone, specialiteId: specialites.find((s) => s.libelle === specialite).id, ville,
    adresseCabinet: '10 rue de la Démonstration', tarifConsultation: tarif, dureeConsultationMinutes: 30, biographie: 'Profil fictif.' });
  await api(admin, 'POST', `medecins/${m.id}/disponibilites/lot`,
    { du: jour(1), au: jour(10), heureDebut: '09:00', heureFin: '12:00', dureeMinutes: 30 });
}
const tous = await medecins();
const medecin = (nom) => tous.find((m) => m.nom === nom).id;

// 3. Dossiers et consultations (dossiers-patients-service)
const dossiers = [
  ['patient1@medibook.tn', 'A+', 'Pénicilline', 'Asthme léger', [
    ['Ben Salah', '2026-10-05T09:30:00', 'Douleur thoracique à l\'effort', 'Examen cardiaque normal', 'Repos et surveillance'],
    ['Trabelsi', '2026-11-12T11:00:00', 'Fatigue persistante', 'Carence légère en fer', 'Fer pendant un mois'],
    ['Ben Salah', '2026-12-14T10:00:00', 'Contrôle cardiologique annuel', 'Tension normale', 'Aucun traitement']]],
  ['patient2@medibook.tn', 'O-', 'Aucune connue', 'Aucun', [
    ['Trabelsi', '2026-09-22T14:00:00', 'Fièvre et toux', 'Grippe saisonnière', 'Repos, paracétamol'],
    ['Trabelsi', '2026-10-20T15:30:00', 'Mal de dos', 'Contracture musculaire', 'Kinésithérapie'],
    ['Ben Salah', '2026-12-02T09:00:00', 'Palpitations', 'Stress', 'Réduire le café']]],
  ['nour.gharbi@medibook.tn', 'B+', 'Arachides', 'Eczéma', [
    ['Mansouri', '2026-10-08T10:30:00', 'Plaques rouges sur les bras', 'Eczéma', 'Crème hydratante'],
    ['Mansouri', '2026-11-09T10:30:00', 'Suivi de l\'eczéma', 'Amélioration', 'Poursuivre la crème'],
    ['Trabelsi', '2026-12-10T16:00:00', 'Maux de tête', 'Fatigue visuelle', 'Pauses devant l\'écran']]],
  ['yassine.mejri@medibook.tn', 'AB+', 'Pollen', 'Hypertension', [
    ['Ben Salah', '2026-09-15T08:30:00', 'Tension élevée', 'Hypertension modérée', 'Régime pauvre en sel'],
    ['Ben Salah', '2026-10-15T08:30:00', 'Contrôle de la tension', 'Tension en baisse', 'Poursuivre le régime'],
    ['Ben Salah', '2026-12-15T08:30:00', 'Contrôle de la tension', 'Tension stable', 'Contrôle dans trois mois']]],
  ['mariem.haddad@medibook.tn', 'A-', 'Aucune connue', 'Aucun', [
    ['Chaabane', '2026-10-01T11:00:00', 'Vaccination', 'Bon état général', 'Aucun traitement'],
    ['Trabelsi', '2026-11-03T09:00:00', 'Mal de gorge', 'Angine', 'Repos et hydratation'],
    ['Mansouri', '2026-12-08T12:00:00', 'Contrôle d\'un grain de beauté', 'Bénin', 'Contrôle dans un an']]],
];
for (const [email, groupeSanguin, allergies, antecedentsMedicaux, consultations] of dossiers) {
  const patientId = compte(email).id;
  await api(med, 'POST', 'dossiers-patients', { patientId, groupeSanguin, allergies, antecedentsMedicaux }, [409]);
  const d = await api(med, 'GET', `dossiers-patients/patient/${patientId}`);
  if (d.allergies !== allergies) await api(med, 'PATCH', `dossiers-patients/${d.id}`, { groupeSanguin, allergies, antecedentsMedicaux });
  for (const [nom, dateConsultation, motif, diagnostic, traitement] of consultations)
    if (!d.consultations.some((c) => c.motif === motif && c.dateConsultation.startsWith(dateConsultation.slice(0, 10))))
      await api(med, 'POST', `dossiers-patients/${d.id}/consultations`,
        { medecinId: medecin(nom), dateConsultation, motif, diagnostic, traitement, observations: 'Donnée fictive' });
}

// 4. Rendez-vous (rendezvous-service) : le patient réserve, le médecin confirme
const actifs = (await api(admin, 'GET', 'rendezvous?taille=100')).filter((r) => r.statut !== 'ANNULE');
for (const [login, email, nom, motif, statut] of [
  ['patient1', 'patient1@medibook.tn', 'Ben Salah', 'Suivi cardiologique', 'CONFIRME'],
  ['patient2', 'patient2@medibook.tn', 'Ben Salah', 'Résultats d\'analyse'],
  ['nour.gharbi@medibook.tn', 'nour.gharbi@medibook.tn', 'Mansouri', 'Contrôle de l\'eczéma'],
  ['yassine.mejri@medibook.tn', 'yassine.mejri@medibook.tn', 'Ben Salah', 'Contrôle de la tension', 'CONFIRME'],
  ['mariem.haddad@medibook.tn', 'mariem.haddad@medibook.tn', 'Chaabane', 'Rappel de vaccin']]) {
  if (actifs.some((r) => r.patientId === compte(email).id && r.motif === motif)) continue;
  const libre = (await api(admin, 'GET', `medecins/${medecin(nom)}/disponibilites?du=${jour(1)}&au=${jour(20)}`)).find((c) => c.statut === 'LIBRE');
  const rdv = await api(await jeton(login), 'POST', 'rendezvous', { disponibiliteId: libre.id, motif });
  if (statut) await api(med, 'PATCH', `rendezvous/${rdv.id}/statut`, { statut });
}

// 5. Activité pour le tableau de bord : d'autres demandes, dont quelques annulations
const connus = await api(admin, 'GET', 'rendezvous?taille=100');
const activite = [
  ['patient1', 'Trabelsi', 2, 'Bilan de santé'], ['patient2', 'Ben Salah', 3, 'Électrocardiogramme', true],
  ['nour.gharbi@medibook.tn', 'Ben Salah', 5, 'Avis cardiologique'], ['yassine.mejri@medibook.tn', 'Ben Salah', 5, 'Suivi du traitement', true],
  ['mariem.haddad@medibook.tn', 'Mansouri', 5, 'Contrôle annuel de la peau'], ['patient1', 'Ben Salah', 6, 'Épreuve d\'effort', true],
  ['patient2', 'Trabelsi', 5, 'Mal de dos, suite'], ['nour.gharbi@medibook.tn', 'Chaabane', 6, 'Certificat médical']];
for (const [login, nom, dans, motif, annule] of activite) {
  if (connus.some((r) => r.motif === motif)) continue;
  const libres = (await api(admin, 'GET', `medecins/${medecin(nom)}/disponibilites?du=${jour(dans)}&au=${jour(dans + 7)}`)).filter((c) => c.statut === 'LIBRE');
  if (!libres.length) continue;
  const tok = await jeton(login);
  const r = await api(tok, 'POST', 'rendezvous', { disponibiliteId: libres[Math.min(dans, libres.length - 1)].id, motif });
  if (annule) await api(tok, 'PATCH', `rendezvous/${r.id}/statut`, { statut: 'ANNULE' });
}

const liste = await api(med, 'GET', 'dossiers-patients');
console.log(`Comptes : ${(await comptes()).length}, médecins : ${tous.length}, dossiers : ${liste.length}, consultations : ${
  liste.reduce((n, d) => n + d.consultations.length, 0)}, rendez-vous : ${(await api(admin, 'GET', 'rendezvous?taille=100')).length}`);
