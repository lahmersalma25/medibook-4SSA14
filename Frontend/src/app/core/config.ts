/** Le front ne connaît que la Gateway et Keycloak, jamais l'adresse d'un microservice. */
export const CONFIG = {
  gatewayUrl: 'http://localhost:8085',
  keycloak: {
    url: 'http://localhost:8099',
    realm: 'medibook',
    clientId: 'medibook-frontend',
  },
} as const;
