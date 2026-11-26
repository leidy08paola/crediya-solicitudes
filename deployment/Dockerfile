FROM eclipse-temurin:25-jre-alpine
RUN addgroup -S app && adduser -S appuser -G app
WORKDIR /app
COPY *.jar app.jar
USER appuser
ENV JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=70"
ENTRYPOINT ["/bin/sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
