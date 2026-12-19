# ---- Build stage: install dependencies and build the static files ----
FROM node:26-alpine AS build
WORKDIR /app

# Copy the manifests first so the npm install layer is cached between builds
COPY package.json package-lock.json ./
RUN npm ci

# src/api/schema.d.ts is committed, so the build needs no running backend
COPY . .
RUN npm run build

# ---- Runtime stage: nginx serves the files and proxies /api to the backend ----
# The unprivileged image runs as a non-root user and listens on 8080
FROM nginxinc/nginx-unprivileged:stable-alpine

# Rendered with envsubst at start-up into /etc/nginx/conf.d/default.conf
COPY nginx.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /app/dist /usr/share/nginx/html

# Where the Spring app is reachable from this container
ENV BACKEND_URL=http://backend:8080
# Host header sent to the backend: an nginx variable, inserted literally and evaluated by nginx
ENV BACKEND_HOST_HEADER=\$http_host
# Only substitute our own variables, leaving nginx's $uri, $host etc. alone
ENV NGINX_ENVSUBST_FILTER=^BACKEND_(URL|HOST_HEADER)$

EXPOSE 8080
