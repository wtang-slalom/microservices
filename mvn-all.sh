#!/usr/bin/env bash
set -euo pipefail

# Default to 'clean package -DskipTests' if no args provided
MVN_ARGS=("${@:-clean package -DskipTests}")

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
JAVA_8_HOME="${JAVA_8_HOME:-$HOME/.sdkman/candidates/java/8.514.1.1-amzn}"
JAVA_21_HOME="${JAVA_21_HOME:-$HOME/.sdkman/candidates/java/21.0.13.1+2-tem}"

# Note: support-services/zipkin-service is replaced by openzipkin/zipkin container
# and support-services/turbine-service is retired in favor of Resilience4j Actuator metrics.
SERVICES=(
  "support-services/config-service"
  "support-services/eureka-server"
  "core-services/Employee-Ratings"
  "core-services/Employee-Details"
  "core-services/Employee-Salaries"
  "core-services/Employee-Composite"
)

for svc in "${SERVICES[@]}"; do
  pom="${SCRIPT_DIR}/${svc}/pom.xml"
  if grep -q '<java.version>21</java.version>' "$pom"; then
    echo "==> Building ${svc} (JDK 21 / Spring Boot 4)..."
    JAVA_HOME="${JAVA_21_HOME}" PATH="${JAVA_21_HOME}/bin:${PATH}" mvn -B -f "$pom" ${MVN_ARGS[@]}
  else
    echo "==> Building ${svc} (JDK 8 / Spring Boot 1.5)..."
    JAVA_HOME="${JAVA_8_HOME}" PATH="${JAVA_8_HOME}/bin:${PATH}" mvn -B -f "$pom" ${MVN_ARGS[@]}
  fi
done
