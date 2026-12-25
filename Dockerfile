# =====================================================================
# Dockerfile = a recipe that packs your app and everything it needs
# (Java, the jar) into one "image" that can run anywhere.
# Two stages: stage 1 builds the jar, stage 2 is the small final image.
# =====================================================================

# ---------- Stage 1: build the jar (this stage is thrown away later) ----------
# Image with Maven + Java 21. Use the same Java version as your pom.xml.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

# Copy pom.xml first and download libraries. Docker remembers this step,
# so later builds are faster when only your code changed.
COPY pom.xml .
RUN mvn -B -ntp dependency:go-offline

# Now copy the source code and build.
# -DskipTests: the tests already ran in CI, no need to run them twice.
COPY src ./src
RUN mvn -B -ntp package -DskipTests

# ---------- Stage 2: the image that actually runs ----------
# Java runtime only (no Maven, no compiler): much smaller.
FROM eclipse-temurin:21-jre
WORKDIR /app

# Run as a normal user instead of root (safer).
RUN addgroup --system app && adduser --system --ingroup app app
USER app

# Take only the finished jar from stage 1.
COPY --from=build /app/target/*.jar app.jar

# Start the app.
#  - Render tells us which port to use through the PORT variable;
#    ${PORT:-8080} means "use PORT, or 8080 if it isn't set".
#  - MaxRAMPercentage=60 + SerialGC keep memory low: the free plan has only 512 MB.
#  - "exec" lets Java receive shutdown signals properly.
ENTRYPOINT ["sh", "-c", "exec java -XX:MaxRAMPercentage=60 -XX:+UseSerialGC -Dserver.port=${PORT:-8080} -jar app.jar"]