# ── Build stage ──────────────────────────────────────────────────────────────
FROM node:20-alpine AS builder
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --silent
COPY . .
RUN npm run build

# ── Runtime stage (nginx) ─────────────────────────────────────────────────────
FROM nginx:alpine
COPY --from=builder /app/build /usr/share/nginx/html
# Defaults to a backend running on the Docker host. Override with, for example,
# BACKEND_UPSTREAM=http://audit-backend:8081 when both services share a network.
ENV BACKEND_UPSTREAM=http://host.docker.internal:8081
ENV NGINX_ENVSUBST_FILTER=BACKEND_UPSTREAM
# The official nginx entrypoint renders templates before starting nginx.
COPY nginx.conf /etc/nginx/templates/default.conf.template
EXPOSE 80
