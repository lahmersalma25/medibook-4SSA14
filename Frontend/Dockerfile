# ---- Étape 1 : build Angular
FROM node:24-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
RUN npm run build

# ---- Étape 2 : Nginx sert l'application (les appels API vont directement à la Gateway)
FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/medibook-frontend/browser /usr/share/nginx/html
EXPOSE 80
