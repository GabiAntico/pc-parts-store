# The store's frontend (D-002, D-015). Build context: frontend/.

FROM node:26-alpine AS build
WORKDIR /src
# The dependencies first, so they stay cached while only the code changes.
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
# The checks run in CI and in scripts/check-in-docker.sh, not here.
RUN npm run build

FROM nginxinc/nginx-unprivileged:1.30-alpine
# Where /api goes. The image reads the container's DNS servers into NGINX_LOCAL_RESOLVERS.
ENV API_UPSTREAM=http://backend:8080 \
    NGINX_ENTRYPOINT_LOCAL_RESOLVERS=1
COPY nginx/security-headers.conf /etc/nginx/snippets/security-headers.conf
COPY nginx/default.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /src/dist/frontend/browser /usr/share/nginx/html
EXPOSE 8080
