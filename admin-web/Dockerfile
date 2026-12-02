FROM node:22-bookworm-slim AS build
WORKDIR /web
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
ARG VITE_API_BASE_URL
ARG VITE_GOOGLE_WEB_CLIENT_ID
ENV VITE_API_BASE_URL=$VITE_API_BASE_URL VITE_GOOGLE_WEB_CLIENT_ID=$VITE_GOOGLE_WEB_CLIENT_ID
RUN node scripts/validate-deploy-env.mjs && npm run build

FROM nginx:stable-alpine
ENV PORT=8080
COPY nginx/default.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /web/dist /usr/share/nginx/html
EXPOSE 8080
# The official entrypoint substitutes PORT at startup and execs nginx (SIGTERM).
CMD ["nginx", "-g", "daemon off;"]
