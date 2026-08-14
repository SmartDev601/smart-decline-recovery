FROM gradle:8.13-jdk21-alpine AS build
WORKDIR /app
COPY settings.gradle.kts build.gradle.kts gradle.properties ./
COPY src src
RUN gradle bootJar -x test --no-daemon

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S yuno && adduser -S yuno -G yuno
COPY --from=build /app/build/libs/*.jar app.jar
USER yuno
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
