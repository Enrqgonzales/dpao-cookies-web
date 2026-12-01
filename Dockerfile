# Imagen de D'PAO Cookies para Railway (o cualquier servidor con Docker).
# Etapa 1: Maven compila el proyecto, corre las pruebas y arma el .war.
FROM maven:3.9-eclipse-temurin-17 AS compilacion
WORKDIR /proyecto
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package

# Etapa 2: Tomcat 9 con Java 17 sirve la aplicación en la raíz del sitio (/).
FROM tomcat:9.0-jdk17-temurin
ENV TZ=America/Lima
RUN rm -rf /usr/local/tomcat/webapps/*
COPY --from=compilacion /proyecto/target/dpao-cookies-web.war /usr/local/tomcat/webapps/ROOT.war
EXPOSE 8080
# Railway indica el puerto en la variable PORT; sin ella se usa 8080.
# La base de datos y la cuenta de acceso llegan por variables: DPAO_DB_URL, DPAO_DB_USER,
# DPAO_DB_PASSWORD, DPAO_APP_USER y DPAO_APP_PASSWORD (nunca se escriben en la imagen).
CMD ["sh", "-c", "sed -i \"s/port=\\\"8080\\\"/port=\\\"${PORT:-8080}\\\"/\" conf/server.xml && exec catalina.sh run"]
