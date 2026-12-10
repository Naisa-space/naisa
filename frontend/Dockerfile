FROM node:24.15.0-alpine AS build

WORKDIR /app

COPY package.json package-lock.json ./
COPY packages/ui/package.json ./packages/ui/
RUN npm ci

COPY . .

ARG VITE_API_BASE_URL=/api
ENV VITE_API_BASE_URL=${VITE_API_BASE_URL}

RUN npm run lint:check \
    && npm run type-check \
    && npm run build-only

FROM nginx:1.29-alpine AS runtime

COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html

EXPOSE 80

HEALTHCHECK --interval=5s --timeout=5s --retries=20 \
  CMD wget -q -O - http://127.0.0.1/ >/dev/null 2>&1 || exit 1
