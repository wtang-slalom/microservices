#!/usr/bin/env bash
set -euo pipefail

# Default to 'clean package -DskipTests' if no args provided
MVN_ARGS=("${@:-clean package -DskipTests}")

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

SERVICES=(
  "support-services/config-service"
  "support-services/eureka-server"
  "support-services/turbine-service"
  "support-services/zipkin-service"
  "core-services/Employee-Ratings"
  "core-services/Employee-Details"
  "core-services/Employee-Salaries"
  "core-services/Employee-Composite"
)

for svc in "${SERVICES[@]}"; do
  echo "==> Building ${svc}..."
  mvn -B -f "${SCRIPT_DIR}/${svc}/pom.xml" ${MVN_ARGS[@]}
done
