# =============================================================================
# Imagen del frontend SGF (Next.js 16) — build multi-etapa en modo standalone
#   docker build -t sgf-frontend --build-arg NEXT_PUBLIC_API_URL=http://localhost:8080/api/v1 ./frontend
# =============================================================================
FROM node:22-alpine AS deps
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci

FROM node:22-alpine AS build
WORKDIR /app
# NEXT_PUBLIC_* se incrusta en el bundle del navegador en tiempo de build
# Los rewrites de next.config.ts también se fijan en el build (routes-manifest.json):
# BACKEND_INTERNAL_URL es la URL del backend vista desde el contenedor del frontend.
ARG NEXT_PUBLIC_API_URL=http://localhost:8080/api/v1
ARG BACKEND_INTERNAL_URL=http://backend:8080
ENV NEXT_PUBLIC_API_URL=$NEXT_PUBLIC_API_URL \
    BACKEND_INTERNAL_URL=$BACKEND_INTERNAL_URL \
    NEXT_OUTPUT=standalone \
    NEXT_TELEMETRY_DISABLED=1
COPY --from=deps /app/node_modules ./node_modules
COPY . .
RUN npm run build

FROM node:22-alpine AS runtime
WORKDIR /app
ENV NODE_ENV=production \
    NEXT_TELEMETRY_DISABLED=1 \
    PORT=3000 \
    HOSTNAME=0.0.0.0
RUN addgroup -S sgf && adduser -S sgf -G sgf
COPY --from=build --chown=sgf:sgf /app/.next/standalone ./
COPY --from=build --chown=sgf:sgf /app/.next/static ./.next/static
COPY --from=build --chown=sgf:sgf /app/public ./public
USER sgf
EXPOSE 3000
HEALTHCHECK --interval=30s --timeout=5s --start-period=30s --retries=3 \
    CMD wget -qO- http://127.0.0.1:3000/ >/dev/null || exit 1
CMD ["node", "server.js"]
