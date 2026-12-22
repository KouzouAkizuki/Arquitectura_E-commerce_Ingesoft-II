# =============================================================================
# Frontend — build multi-stage
# Stage 1: build Vite. Stage 2: nginx que sirve el estático y proxea /api.
# =============================================================================
FROM node:20-alpine AS build
WORKDIR /build

COPY package*.json ./
RUN npm ci

COPY . .
# La URL de la API es relativa (/api) para que el navegador la envíe al mismo
# origen y nginx la proxeé al backend del compose (location /api/ en nginx.conf).
# Sin este ENV, `src/api/client.ts` caería en el default 'http://localhost:8080/api'
# y el SPA conteinerizado nunca alcanzaría la API.
ARG VITE_API_URL=/api
ENV VITE_API_URL=${VITE_API_URL}
RUN npm run build

FROM nginx:1.27-alpine
COPY --from=build /build/dist /usr/share/nginx/html
COPY nginx.conf /etc/nginx/conf.d/default.conf
EXPOSE 80