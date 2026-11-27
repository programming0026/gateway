# ---- Build stage: compiles the application with Node (Angular 22 needs Node 22.22+, 24.15+ or 26+) ----
FROM node:24-alpine AS build
WORKDIR /build

# Install the dependencies first so this layer is cached until the lock file changes
COPY package.json package-lock.json ./
RUN npm ci

COPY . .
RUN npx ng build --configuration production

# ---- Runtime stage: nginx (unprivileged) serving the static files and proxying /api/ to the admin API ----
FROM nginxinc/nginx-unprivileged:alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /build/dist/angular-gateway/browser /usr/share/nginx/html

EXPOSE 8080
