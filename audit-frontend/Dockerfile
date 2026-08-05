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
# Performance-tuned nginx config (gzip, caching, upload size, SPA fallback, health probe)
COPY nginx.conf /etc/nginx/conf.d/default.conf
EXPOSE 80
