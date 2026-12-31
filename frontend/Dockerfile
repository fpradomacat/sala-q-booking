# Build stage: install exactly what package-lock.json says and build for production.
FROM node:24-alpine AS build
WORKDIR /build
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npm run build

# Runtime stage: static files served by nginx, which also proxies /api to the backend.
FROM nginx:1.29-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /build/dist/sala-q-frontend/browser /usr/share/nginx/html
EXPOSE 80
