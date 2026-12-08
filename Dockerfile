# Multi-stage build. The same image runs the API and the analytics worker.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre-alpine
RUN apk add --no-cache curl \
    && addgroup -S scaleurl \
    && adduser -S scaleurl -G scaleurl
WORKDIR /app
COPY --from=build /src/target/scaleurl-0.0.1-SNAPSHOT.jar /app/scaleurl.jar
COPY docker/entrypoint.sh /entrypoint.sh
RUN sed -i 's/\r$//' /entrypoint.sh \
    && chmod 755 /entrypoint.sh \
    && chown scaleurl:scaleurl /app/scaleurl.jar
USER scaleurl
EXPOSE 8080
ENV TZ=Asia/Kolkata \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["/entrypoint.sh"]
