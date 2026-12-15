# Runtime image: the jar is built beforehand (see scripts/package.ps1) and copied in.
FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 --no-create-home festpro
WORKDIR /app
COPY festpro.jar /app/festpro.jar
USER festpro
EXPOSE 8080
# JAVA_TOOL_OPTIONS from the environment is read by the JVM, e.g. -Xmx512m.
ENTRYPOINT ["java", "-jar", "/app/festpro.jar"]
