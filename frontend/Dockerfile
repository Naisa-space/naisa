FROM node:24.15.0-alpine AS build

WORKDIR /app

# package.json의 packageManager에 적힌 pnpm 버전을 corepack으로 쓴다.
ENV COREPACK_ENABLE_DOWNLOAD_PROMPT=0
RUN corepack enable pnpm

COPY package.json pnpm-lock.yaml pnpm-workspace.yaml ./
COPY packages/ui/package.json ./packages/ui/
RUN pnpm install --frozen-lockfile

COPY . .

ARG VITE_API_BASE_URL=/api
ENV VITE_API_BASE_URL=${VITE_API_BASE_URL}
# .env.production의 Vercel용 백엔드 주소를 쓰지 않고 같은 출처를 쓴다(빈 값이면 화면 주소).
ARG VITE_BACKEND_BASE_URL=
ENV VITE_BACKEND_BASE_URL=${VITE_BACKEND_BASE_URL}

RUN pnpm run lint:check \
    && pnpm run type-check \
    && pnpm run build-only

FROM nginx:1.29-alpine AS runtime

COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html

EXPOSE 80

HEALTHCHECK --interval=5s --timeout=5s --retries=20 \
  CMD wget -q -O - http://127.0.0.1/ >/dev/null 2>&1 || exit 1
