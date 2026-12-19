# ---- Build stage: compile and package with Maven on JDK 25 ----
FROM maven:3-eclipse-temurin-25 AS build
WORKDIR /app

# Copy the POM first so dependency/plugin downloads are cached between builds
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -q package -DskipTests

# ---- Runtime stage: slim JRE plus the X11 libraries Swing needs ----
FROM eclipse-temurin:25-jre
RUN apt-get update && apt-get install -y --no-install-recommends \
        libxext6 libxrender1 libxtst6 libxi6 libxrandr2 \
        libfreetype6 fontconfig fonts-dejavu-core \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app
COPY --from=build /app/target/calculator.jar calculator.jar

# Render the window on an X server running on the host (set DISPLAY at run time)
ENTRYPOINT ["java", "-jar", "calculator.jar"]
