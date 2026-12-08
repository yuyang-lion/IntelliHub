# Stage 1: Build Vue 3 SPA
FROM node:20-alpine AS frontend-builder
WORKDIR /app/frontend-vue
COPY frontend-vue/package*.json ./
RUN npm ci
COPY frontend-vue/ ./
RUN npm run build

# Stage 2: Build Spring Boot 3 Fat JAR with embedded SPA
FROM maven:3.9.9-eclipse-temurin-17-alpine AS backend-builder
WORKDIR /app/backend-java
COPY backend-java/pom.xml ./
RUN mvn -B -q dependency:go-offline
COPY backend-java/src ./src
COPY --from=frontend-builder /app/frontend-vue/dist ./src/main/resources/static
RUN mvn -B -DskipTests package

# Stage 3: Minimal JRE 17 Runtime
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=backend-builder /app/backend-java/target/*.jar app.jar
EXPOSE 8080
ENV SERVER_PORT=8080 \
    APP_DEMO_MODE=false
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
