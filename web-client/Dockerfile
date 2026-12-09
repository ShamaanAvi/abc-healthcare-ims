# syntax=docker/dockerfile:1
# ============================================================================
#  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
#  Module     : web-client
#  File       : Dockerfile
#  Author     : Shaamil
#  Created    : 2026-12-10
#  Purpose    : Multi-stage image: type-check and build the React app with
#               Node 22, then serve the static files with nginx as a non-root
#               user on port 8080 (published as 5173). VITE_API_BASE is baked
#               in at build time. Build context is web-client/.
#  Design ref : TRD Section 12 and 14
#  Traces to  : FR14, NFR9
# ============================================================================

# ---- build stage ------------------------------------------------------------
FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci --no-audit --no-fund
COPY . .
ARG VITE_API_BASE=http://localhost:8080
ENV VITE_API_BASE=${VITE_API_BASE}
RUN npm run build

# ---- runtime stage ----------------------------------------------------------
FROM nginxinc/nginx-unprivileged:1.29-alpine
# Origin the browser may call (CSP connect-src); filled into the nginx template.
ARG VITE_API_BASE=http://localhost:8080
ENV API_ORIGIN=${VITE_API_BASE}
COPY nginx/default.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=3s --retries=5 CMD wget -qO- http://127.0.0.1:8080/healthz || exit 1
