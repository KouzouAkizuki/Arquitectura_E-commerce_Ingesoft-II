# syntax=docker/dockerfile:1

ARG APP_NAME=shop-frontend
ARG APP_VERSION=0.0.0-dev
ARG APP_REVISION=unknown
ARG APP_CREATED=1970-01-01T00:00:00Z
ARG APP_TITLE="Shop Frontend"
ARG APP_DESCRIPTION="SPA React + TypeScript (Vite) servida por nginx"
ARG APP_LICENSE="AGPL-3.0-or-later"
ARG APP_SOURCE=""
ARG APP_URL=""

LABEL org.opencontainers.image.title="${APP_TITLE}" \
      org.opencontainers.image.description="${APP_DESCRIPTION}" \
      org.opencontainers.image.version="${APP_VERSION}" \
      org.opencontainers.image.revision="${APP_REVISION}" \
      org.opencontainers.image.created="${APP_CREATED}" \
      org.opencontainers.image.licenses="${APP_LICENSE}" \
      org.opencontainers.image.source="${APP_SOURCE}" \
      org.opencontainers.image.url="${APP_URL}"

# ===========================================================================
# STAGE 1 — build.
# ===========================================================================
FROM node:20-alpine AS build
WORKDIR /build

COPY package*.json ./
RUN --mount=type=cache,target=/root/.npm \
    npm ci

COPY . .
ARG VITE_API_URL=/api
ENV VITE_API_URL=${VITE_API_URL}
RUN npm run build

# ===========================================================================
# STAGE 2 — final.
# ===========================================================================
FROM nginx:1.27-alpine

ARG APP_NAME
ARG APP_VERSION
ARG APP_REVISION
ARG APP_CREATED
ARG APP_TITLE
ARG APP_DESCRIPTION
ARG APP_LICENSE
ARG APP_SOURCE
ARG APP_URL
LABEL org.opencontainers.image.title="${APP_TITLE}" \
      org.opencontainers.image.description="${APP_DESCRIPTION}" \
      org.opencontainers.image.version="${APP_VERSION}" \
      org.opencontainers.image.revision="${APP_REVISION}" \
      org.opencontainers.image.created="${APP_CREATED}" \
      org.opencontainers.image.licenses="${APP_LICENSE}" \
      org.opencontainers.image.source="${APP_SOURCE}" \
      org.opencontainers.image.url="${APP_URL}"

COPY --from=build /build/dist /usr/share/nginx/html
COPY nginx.conf /etc/nginx/conf.d/default.conf

USER 101:101

HEALTHCHECK --interval=30s --timeout=3s --start-period=5s --retries=3 \
  CMD wget -qO- http://127.0.0.1:80/ >/dev/null 2>&1 || exit 1

EXPOSE 80

CMD ["nginx", "-g", "daemon off;"]