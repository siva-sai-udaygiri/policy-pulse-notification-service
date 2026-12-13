FROM maven:3.9.9-eclipse-temurin-21 AS build
ENV MAVEN_OPTS=-Xmx384m
WORKDIR /build
COPY pom.xml .
COPY src src
RUN mvn -B -ntp -DskipTests package

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build --chown=app:app /build/target/policy-pulse-notification-service-0.0.1-SNAPSHOT.jar app.jar
USER app
EXPOSE 8083 9093
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["java","-jar","app.jar"]
