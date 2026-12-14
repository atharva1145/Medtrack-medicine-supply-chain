FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY medtrack-common/pom.xml medtrack-common/
COPY medtrack-user-pharmacy/pom.xml medtrack-user-pharmacy/
COPY medtrack-catalog/pom.xml medtrack-catalog/
COPY medtrack-inventory-batch/pom.xml medtrack-inventory-batch/
COPY medtrack-transfer/pom.xml medtrack-transfer/
COPY medtrack-notification-forecast/pom.xml medtrack-notification-forecast/
COPY medtrack-app/pom.xml medtrack-app/
COPY . .
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /app/medtrack-app/target/medtrack-app-1.0.0.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
