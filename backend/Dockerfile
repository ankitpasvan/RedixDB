FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src ./src
RUN mvn -q clean package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --home /app redix && mkdir -p /data && chown redix:redix /data /app
COPY --from=build /app/target/redixdb-0.0.1-SNAPSHOT.jar app.jar
USER redix
EXPOSE 6379
VOLUME ["/data"]
ENTRYPOINT ["java", "-jar", "app.jar", "6379", "/data"]
