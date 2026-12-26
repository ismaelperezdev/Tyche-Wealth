FROM eclipse-temurin:21-jdk AS build

WORKDIR /app

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY clients/market-data-client/pom.xml clients/market-data-client/pom.xml
COPY clients/user-client/pom.xml clients/user-client/pom.xml
COPY clients/portfolio-client/pom.xml clients/portfolio-client/pom.xml
COPY libraries/redis-support/pom.xml libraries/redis-support/pom.xml
COPY libraries/listing-support/pom.xml libraries/listing-support/pom.xml
COPY libraries/service-auth-support/pom.xml libraries/service-auth-support/pom.xml
COPY services/user-service/pom.xml services/user-service/pom.xml
COPY services/portfolio-service/pom.xml services/portfolio-service/pom.xml
COPY services/market-data-service/pom.xml services/market-data-service/pom.xml
COPY services/gateway-bff/pom.xml services/gateway-bff/pom.xml

RUN chmod +x mvnw
RUN ./mvnw -pl services/market-data-service -am dependency:go-offline

COPY libraries/redis-support/src/ libraries/redis-support/src/
COPY libraries/listing-support/src/ libraries/listing-support/src/
COPY libraries/service-auth-support/src/ libraries/service-auth-support/src/
COPY services/market-data-service/src/ services/market-data-service/src/

RUN ./mvnw -pl services/market-data-service -am clean package -DskipTests

FROM eclipse-temurin:21-jre

WORKDIR /app

COPY --from=build /app/services/market-data-service/target/*.jar app.jar
RUN useradd --system --create-home --uid 10001 appuser
USER 10001:10001

EXPOSE 8081

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
