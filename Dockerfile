# Java/Maven chỉ chạy trong Docker, máy không cần cài gì (cùng tinh thần bank_project).
# Chạy cả hệ thống (từ thư mục gốc dự án):
#   docker compose up --build
# Chạy unit test:
#   docker build --target test .

FROM maven:3-eclipse-temurin-21 AS deps
WORKDIR /build
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

FROM deps AS test
COPY src ./src
RUN mvn -B test

FROM deps AS build
COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre AS runtime
WORKDIR /app
COPY --from=build /build/target/app.jar app.jar
RUN useradd --system --uid 10001 app
USER app
EXPOSE 8080
# MaxRAMPercentage: the JVM sizes its heap from the container limit (Render's free plan has only 512 MB).
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-jar", "/app/app.jar"]
