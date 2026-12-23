FROM node:22-bookworm-slim AS ui
WORKDIR /ui
COPY frontend/package*.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ ./
RUN VITE_SHOWCASE=true npm run build

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app/backend
COPY backend/pom.xml ./
COPY database/schema.sql ../database/
COPY backend/src/main/ src/main/
COPY --from=ui /ui/dist/ src/main/resources/static/
RUN mvn -B -ntp -DskipTests package

FROM ubuntu:24.04
RUN apt-get update && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
    openjdk-21-jre-headless mysql-server-core-8.0 mysql-client-core-8.0 ca-certificates fonts-dejavu-core \
    && useradd -m -s /usr/sbin/nologin ticket
COPY --from=build /app/backend/target/easyticket-backend-*.jar /opt/easyticket.jar
COPY deploy/start.sh /opt/start.sh
USER ticket
WORKDIR /home/ticket
ENV MALLOC_ARENA_MAX=2
EXPOSE 10000
ENTRYPOINT ["/bin/bash","/opt/start.sh"]
