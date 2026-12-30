// Vérifie sur la pile réelle que Prometheus lit chaque service et que Grafana a chargé le tableau de bord.
// Usage : node monitoring.mjs   (pile lancée avec docker-compose.monitoring.yml)
const PROM = 'http://localhost:9090', GRAFANA = 'http://localhost:3000';
const SERVICES = ['dossiers-patients-service', 'medecins-service', 'rabbitmq'];
let ko = 0;
const verif = (lib, cond, detail = '') => { if (!cond) ko++; console.log(`${cond ? 'OK   ' : 'ÉCHEC'} ${lib}${detail !== '' ? ' — ' + detail : ''}`); };
const valeur = async (q) => {
  const r = await fetch(`${PROM}/api/v1/query?query=${encodeURIComponent(q)}`);
  return (await r.json()).data?.result ?? [];
};

let actifs = [];
for (let i = 0; i < 30 && actifs.length < SERVICES.length; i++) {
  actifs = (await valeur('up == 1').catch(() => [])).map((x) => x.metric.job);
  if (actifs.length < SERVICES.length) await new Promise((r) => setTimeout(r, 2000));
}
for (const s of SERVICES) verif(`Prometheus lit ${s}`, actifs.includes(s));
const total = await valeur('medibook_consultations_ajoutees_total');
verif('Compteur métier des consultations présent', total.length === 1, total[0]?.value[1]);

const auth = { Authorization: 'Basic ' + Buffer.from(`admin:${process.env.GRAFANA_PASSWORD ?? 'medibook'}`).toString('base64') };
const r = await fetch(`${GRAFANA}/api/dashboards/uid/medibook`, { headers: auth });
const tableau = r.ok ? (await r.json()).dashboard : null;
verif('Tableau de bord Grafana chargé', !!tableau, tableau?.title);
for (const p of tableau?.panels ?? []) {
  if (p.title === 'Réponses en erreur') continue; // vide quand tout va bien
  for (const t of p.targets) verif(`Panneau « ${p.title} » a des données`, (await valeur(t.expr)).length > 0);
}
process.exitCode = ko ? 1 : 0;
