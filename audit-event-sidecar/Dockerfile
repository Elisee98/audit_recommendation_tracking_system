# Decoupled event-logging sidecar (observability layer).
FROM node:20-alpine
WORKDIR /app
COPY package.json ./
RUN npm install --silent
COPY src ./src
COPY schema.sql ./schema.sql
EXPOSE 8090
ENV PORT=8090
CMD ["node", "src/server.js"]
