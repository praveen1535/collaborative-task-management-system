# ---------- Stage 1: build the React frontend ----------
FROM node:20-alpine AS frontend
WORKDIR /app/frontend
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
# vite.config.js writes the build to ../src/main/resources/static,
# so create that folder first and let Vite fill it.
RUN mkdir -p /app/src/main/resources/static && npm run build

# ---------- Stage 2: build the Spring Boot jar (with the UI inside) ----------
FROM maven:3.9-eclipse-temurin-21 AS backend
WORKDIR /app
COPY pom.xml ./
RUN mvn -q dependency:go-offline -DskipTests || true
COPY src ./src
# Put the freshly built frontend where Spring serves static files from.
COPY --from=frontend /app/src/main/resources/static ./src/main/resources/static
RUN mvn -q package -DskipTests

# ---------- Stage 3: small runtime image ----------
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=backend /app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
