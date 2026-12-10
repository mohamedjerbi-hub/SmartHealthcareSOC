FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -q -DskipTests package dependency:copy-dependencies -DoutputDirectory=target/libs

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/*-SNAPSHOT.jar app.jar
COPY --from=build /app/target/libs ./libs
ENTRYPOINT ["java", "-cp", "app.jar:libs/*", "com.example.simulator.SensorSimulatorApp"]
CMD ["--patient=1", "--duree=0"]
