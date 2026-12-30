# Etapa 1: compilar
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN ./mvnw -B -q dependency:go-offline
COPY src src
RUN ./mvnw -B -q package -DskipTests

# Etapa 2: solo lo necesario para ejecutar, con un usuario sin privilegios
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system apachas
COPY --from=build /app/target/apachas.jar app.jar
USER apachas
ENV SPRING_PROFILES_ACTIVE=postgres
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
