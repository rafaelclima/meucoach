FROM gradle:9.8.2-jdk17 AS build
# The proxy compiles the shared core:coach-contract sources from the repo
# root, so the build context is the repository root (see docker-compose.yml).
WORKDIR /repo
COPY infra/coach-proxy/settings.gradle.kts infra/coach-proxy/build.gradle.kts ./infra/coach-proxy/
COPY infra/coach-proxy/src ./infra/coach-proxy/src
COPY core/coach-contract/src ./core/coach-contract/src
WORKDIR /repo/infra/coach-proxy
RUN gradle installDist --no-daemon -q

FROM eclipse-temurin:17-jre
WORKDIR /app
ENV PORT=8080
COPY --from=build /repo/infra/coach-proxy/build/install/coach-proxy/ ./
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=3s CMD wget -qO- http://localhost:8080/health || exit 1
ENTRYPOINT ["./bin/coach-proxy"]
