# Build the unified JAR. The backend's frontend-maven-plugin installs Node,
# builds frontend/ and copies dist/ into the JAR's static resources, so one
# process serves both the API and the SPA.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY frontend ./frontend
COPY backend ./backend
RUN mvn -B -f backend/pom.xml -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /src/backend/target/*.jar app.jar
EXPOSE 8080
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
