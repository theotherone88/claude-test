
# ---- Build stage: compile and package with Maven on JDK 25 ----
FROM maven:3-eclipse-temurin-25 AS build
WORKDIR /app
 
# Copy the POM first so dependency/plugin downloads are cached between builds
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
 
COPY src ./src
RUN mvn -B -q package -DskipTests \
    && cp target/*.jar app.jar
 
# ---- Runtime stage: slim JRE only ----
FROM eclipse-temurin:25-jre
WORKDIR /app
 
# Run as an unprivileged user instead of root
RUN useradd --system --no-create-home spring
USER spring
 
COPY --from=build /app/app.jar app.jar
 
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
 