# ---- Étape 1 : build Angular
FROM node:24-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
COPY . .
# node_modules est supprimé dans la même étape : 400 Mo de moins dans le cache Docker
RUN --mount=type=cache,target=/root/.npm npm ci --no-audit --no-fund && npm run build && rm -rf node_modules

# ---- Étape 2 : Nginx sert l'application (les appels API vont directement à la Gateway)
FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/medibook-frontend/browser /usr/share/nginx/html
EXPOSE 80
