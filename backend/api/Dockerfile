FROM node:22-alpine AS builder
WORKDIR /app

COPY package.json package-lock.json ./
RUN npm ci

COPY prisma ./prisma
RUN DATABASE_URL="postgresql://placeholder:placeholder@localhost:5432/koms" \
    DIRECT_URL="postgresql://placeholder:placeholder@localhost:5432/koms" \
    npm run prisma:generate

COPY tsconfig*.json nest-cli.json ./
COPY src ./src
RUN npm run build \
    && (test -f /app/dist/main.js || (echo "ERROR: Expected compiled entry point /app/dist/main.js not found" && find /app/dist -maxdepth 5 -type f -print && exit 1)) \
    && npm prune --omit=dev

FROM node:22-alpine AS runner
WORKDIR /app
ENV NODE_ENV=production

RUN addgroup -S koms && adduser -S koms -G koms
COPY --from=builder --chown=koms:koms /app/package.json ./package.json
COPY --from=builder --chown=koms:koms /app/node_modules ./node_modules
COPY --from=builder --chown=koms:koms /app/dist ./dist
COPY --from=builder --chown=koms:koms /app/prisma ./prisma

USER koms
EXPOSE 3000

CMD ["sh", "-c", "npm run prisma:migrate:deploy && node dist/main.js"]
