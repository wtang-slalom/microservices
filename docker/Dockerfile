FROM eclipse-temurin:8-jre
ARG SERVICE_DIR
WORKDIR /app
COPY ${SERVICE_DIR}/target/*.jar /app/app.jar
ENV JAVA_OPTS="-Xms32m -Xmx80m -XX:MaxMetaspaceSize=80m -XX:CompressedClassSpaceSize=24m -XX:ReservedCodeCacheSize=32m -XX:TieredStopAtLevel=1 -Xss256k -XX:+UseSerialGC -Dserver.tomcat.max-threads=15 -Dserver.tomcat.min-spare-threads=2 -Djava.security.egd=file:/dev/./urandom"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar \"$@\"", "--"]
