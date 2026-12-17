# Bases pinned by digest (T-05): a tag move must never silently change the
# build/runtime; bump deliberately by updating tag + digest together.
FROM gradle:9.8.2-jdk17@sha256:55af4a989cc9188c19668b32e52bbd2a0c801da3b849a6e8f5a25e2134845bf5 AS build
# The proxy compiles the shared core:coach-contract sources from the repo
# root, so the build context is the repository root (see docker-compose.yml).
WORKDIR /repo
COPY infra/coach-proxy/settings.gradle.kts infra/coach-proxy/build.gradle.kts ./infra/coach-proxy/
COPY infra/coach-proxy/src ./infra/coach-proxy/src
COPY core/coach-contract/src ./core/coach-contract/src
WORKDIR /repo/infra/coach-proxy
RUN gradle installDist --no-daemon -q

FROM eclipse-temurin:17-jre@sha256:7b3f930567d8ba7b2abb76dda6a57a4ee8d626e561358e59913dd10a86284acf
WORKDIR /app
# T-05: run as a dedicated non-root user. /app/data is pre-created and owned
# by it so a fresh named volume mounted there inherits write access for the
# budget state file (T-04).
RUN groupadd --system app \
    && useradd --system --gid app --no-create-home app \
    && mkdir -p /app/data
ENV PORT=8080
COPY --from=build --chown=app:app /repo/infra/coach-proxy/build/install/coach-proxy/ ./
RUN chown app:app /app/data
USER app
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=3s CMD wget -qO- http://localhost:8080/health || exit 1
ENTRYPOINT ["./bin/coach-proxy"]
