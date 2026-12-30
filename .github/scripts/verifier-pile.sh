#!/usr/bin/env bash
# Contrôle de la pile démarrée par docker compose : sécurité, API via la Gateway, Prometheus et Grafana.
set -euo pipefail

GATEWAY=http://localhost:8085
KEYCLOAK=http://localhost:8099/realms/medibook/protocol/openid-connect/token

# attendre <description> <commande...> : réessaie pendant 4 minutes au plus
attendre() {
  local nom=$1; shift
  for _ in $(seq 48); do
    if "$@" >/dev/null 2>&1; then echo "OK    $nom"; return 0; fi
    sleep 5
  done
  echo "ÉCHEC $nom"; return 1
}

code() { curl -s -o /dev/null -w '%{http_code}' "$@"; }

jeton() {
  curl -fs -d grant_type=password -d client_id=medibook-frontend -d "username=$1" -d password=password "$KEYCLOAK" \
    | jq -er .access_token
}

api_repond() { [ "$(code -H "Authorization: Bearer $PATIENT" "$GATEWAY/api/medecins")" = 200 ]; }

instance_suivie() {
  curl -fsG http://localhost:9090/api/v1/query --data-urlencode 'query=up{job="medecins-service"} == 1' \
    | jq -e '.data.result | length >= 1'
}

tableau_present() {
  curl -fs -u admin:admin http://localhost:3000/api/dashboards/uid/medecins-service | jq -e '.dashboard.panels | length > 0'
}

attendre "Keycloak délivre un jeton" jeton patient1
PATIENT=$(jeton patient1)
attendre "GET /api/medecins avec jeton : 200" api_repond

sans_jeton=$(code "$GATEWAY/api/medecins")
[ "$sans_jeton" = 401 ] || { echo "ÉCHEC sans jeton : $sans_jeton au lieu de 401"; exit 1; }
echo "OK    sans jeton : 401"

mauvais_role=$(code -X POST -H "Authorization: Bearer $PATIENT" -H 'Content-Type: application/json' \
  -d '{"nom":"Test CI"}' "$GATEWAY/api/specialites")
[ "$mauvais_role" = 403 ] || { echo "ÉCHEC mauvais rôle : $mauvais_role au lieu de 403"; exit 1; }
echo "OK    patient qui crée une spécialité : 403"

attendre "Prometheus suit medecins-service" instance_suivie
attendre "Tableau de bord Grafana chargé" tableau_present
