FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

COPY pom.xml ./
COPY src/ ./src/
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app

COPY --from=build /app/target/TechFixOrg-*.jar ./app.jar

ENV DB_URL=jdbc:postgresql://techfixdb:5432/techfix
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
