# --- Stage 1: Build Stage ---
FROM maven:3.8.4-openjdk-17-slim AS build
WORKDIR /app

# Copy everything at once to simplify the build context
COPY . .

# Run the package command directly. 
# We'll add some flags to help with flaky networks.
RUN mvn clean package -DskipTests -B -Dhttp.keepAlive=false -Dmaven.wagon.http.pool=false

# --- Stage 2: Runtime Stage ---
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
