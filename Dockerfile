# syntax=docker/dockerfile:1

FROM maven:3.9-eclipse-temurin-17-alpine AS build
WORKDIR /app

COPY backend/pom.xml ./pom.xml
RUN mvn -B -q dependency:go-offline || true

COPY backend/src ./src
RUN mvn -B -DskipTests package && \
    cp target/*.jar /app/app.jar

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

RUN apk add --no-cache tzdata && \
    cp /usr/share/zoneinfo/America/Lima /etc/localtime && \
    echo "America/Lima" > /etc/timezone && \
    addgroup -S appgroup && adduser -S appuser -G appgroup
ENV TZ=America/Lima
COPY --from=build /app/app.jar ./app.jar
RUN chown appuser:appgroup /app/app.jar

USER appuser
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
  CMD wget -qO- "http://localhost:${PORT:-8080}/actuator/health" >/dev/null || exit 1

ENTRYPOINT ["sh", "-c", "exec java -Duser.timezone=America/Lima -Dserver.port=${PORT:-8080} -jar /app/app.jar"]
