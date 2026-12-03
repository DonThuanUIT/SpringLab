FROM docker.io/library/node:24.23.0-bookworm-slim@sha256:f3690d9da7fcdea20facb2f14f08cbd0f6e442164d8b4bae44f11e850597b48f AS frontend-build
WORKDIR /build/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN node --version && npm --version && npm ci --strict-peer-deps
COPY frontend/ ./
RUN npm run typecheck && npm run build

FROM docker.io/library/eclipse-temurin:21.0.13.1_2-jdk-noble@sha256:ebc309f37978067412a3c572b0c1ecc9f9ac265ca995013bcbda64d115295600 AS backend-build
# The wrapper pins Maven's ZIP checksum and selects a tarball if unzip is absent.
RUN apt-get update \
    && apt-get install -y --no-install-recommends unzip \
    && rm -rf /var/lib/apt/lists/* \
    && command -v sha256sum
WORKDIR /build/backend
COPY --chmod=0755 backend/mvnw ./mvnw
COPY backend/.mvn/ ./.mvn/
COPY backend/pom.xml ./
COPY backend/src/ ./src/
COPY --from=frontend-build /build/frontend/dist/ /build/frontend/dist/
RUN java -version \
    && ./mvnw --version \
    && test -s ../frontend/dist/index.html \
    && ./mvnw -B -ntp -Pbundle-ui clean verify

FROM docker.io/library/eclipse-temurin:21.0.13.1_2-jre-noble@sha256:5112224de7021c323cbd1ba750c49c4366525aaa91d0b24ce8fe8708f78e4600
WORKDIR /app
COPY --from=backend-build /build/backend/target/springlab-0.1.0.jar /app/springlab.jar
USER 10001:10001
ENV SPRING_PROFILES_ACTIVE=seminar,bundled
EXPOSE 8080
ENTRYPOINT ["java", "-Xms128m", "-Xmx384m", "-jar", "/app/springlab.jar"]
