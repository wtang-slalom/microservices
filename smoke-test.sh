#!/usr/bin/env bash
set -euo pipefail

PASS_COUNT=0
FAIL_COUNT=0

pass() {
  echo "  [PASS] $1"
  PASS_COUNT=$((PASS_COUNT + 1))
}

fail() {
  echo "  [FAIL] $1"
  if [[ -n "${2:-}" ]]; then
    echo "         Details: $2"
  fi
  FAIL_COUNT=$((FAIL_COUNT + 1))
}

assert_contains() {
  local label="$1"
  local url="$2"
  local expected="$3"
  local body
  if body="$(curl -fsS --max-time 10 "$url" 2>&1)"; then
    if [[ "$body" == *"$expected"* ]]; then
      pass "$label ($url)"
    else
      fail "$label ($url)" "Expected '$expected', got: $body"
    fi
  else
    fail "$label ($url)" "$body"
  fi
}

check_health() {
  local label="$1"
  local base_url="$2"
  # Supports Spring Boot 4 (/actuator/health/readiness, /actuator/health) and Zipkin/legacy (/health)
  if curl -fsS --max-time 5 "${base_url}/actuator/health/readiness" >/dev/null 2>&1 || \
     curl -fsS --max-time 5 "${base_url}/actuator/health" >/dev/null 2>&1 || \
     curl -fsS --max-time 5 "${base_url}/health" >/dev/null 2>&1; then
    pass "$label health (${base_url})"
  else
    fail "$label health (${base_url})" "Health endpoint did not return 200"
  fi
}

echo "=========================================================="
echo " 1. Support Services Health & Config Checks"
echo "=========================================================="
check_health "Eureka Server" "http://localhost:8761"
check_health "Config Server" "http://localhost:8888"
assert_contains "Config Server properties" "http://localhost:8888/employee-details/default" "New York"
check_health "Zipkin Server" "http://localhost:9411"

echo ""
echo "=========================================================="
echo " 2. Eureka Service Registration Check"
echo "=========================================================="
EUREKA_APPS=""
for _ in {1..10}; do
  EUREKA_APPS="$(curl -fsS -H 'Accept: application/json' http://localhost:8761/eureka/apps 2>/dev/null || true)"
  if [[ "$EUREKA_APPS" == *"EMPLOYEE-DETAILS"* && \
        "$EUREKA_APPS" == *"EMPLOYEE-SALARY"* && \
        "$EUREKA_APPS" == *"EMPLOYEE-RATING"* && \
        "$EUREKA_APPS" == *"COMPOSITE-SERVICE"* ]]; then
    break
  fi
  sleep 2
done

for app in "EMPLOYEE-DETAILS" "EMPLOYEE-SALARY" "EMPLOYEE-RATING" "COMPOSITE-SERVICE"; do
  if [[ "$EUREKA_APPS" == *"$app"* ]]; then
    pass "Eureka registered $app"
  else
    fail "Eureka registered $app" "Not found in http://localhost:8761/eureka/apps"
  fi
done

echo ""
echo "=========================================================="
echo " 3. Core REST Endpoints & Config @RefreshScope"
echo "=========================================================="
check_health "Employee-Details" "http://localhost:1111"
check_health "Employee-Salary"  "http://localhost:2222"
check_health "Employee-Rating"  "http://localhost:3333"
check_health "Composite-Service" "http://localhost:1234"

assert_contains "GET /employees"    "http://localhost:1111/employees"   "Siddharth"
assert_contains "GET /employees/1"  "http://localhost:1111/employees/1" "Hyderabad"
assert_contains "GET /employees/67 (@RefreshScope)" "http://localhost:1111/employees/67" "\"city\":\"New York\""
assert_contains "GET /salaries"     "http://localhost:2222/salaries"    "30000"
assert_contains "GET /salary/1"     "http://localhost:2222/salary/1"    "400000"
assert_contains "GET /ratings"      "http://localhost:3333/ratings"     "Level 5"
assert_contains "GET /ratings/1"    "http://localhost:3333/ratings/1"   "Distinguished Performance"

echo ""
echo "=========================================================="
echo " 4. Resilience4j Circuit Breaker Contracts & Telemetry"
echo "=========================================================="
assert_contains "Employee fallback (/employees/999)" "http://localhost:1111/employees/999" "Fallback Name"
assert_contains "Salary fallback (/salary/999)"      "http://localhost:2222/salary/999"    "Fallback Salary"
assert_contains "Rating fallback (/ratings/999)"     "http://localhost:3333/ratings/999"   "Fallback Rating"
assert_contains "Employee Resilience4j actuator"     "http://localhost:1111/actuator/circuitbreakers" "getEmployeeById"
assert_contains "Salary Resilience4j actuator"       "http://localhost:2222/actuator/circuitbreakers" "getSalaryById"
assert_contains "Rating Resilience4j actuator"       "http://localhost:3333/actuator/circuitbreakers" "getRatingById"

echo ""
echo "=========================================================="
echo " 5. Composite Aggregator & Zipkin Distributed Tracing"
echo "=========================================================="
assert_contains "Composite mashup (/composite/1)" "http://localhost:1234/composite/1" "Distinguished Performance"
assert_contains "Composite trailing-slash (/composite/1/)" "http://localhost:1234/composite/1/" "Distinguished Performance"
assert_contains "Zipkin trace trigger (/zipkin-test)" "http://localhost:1234/zipkin-test" "Successfull"

# Zipkin span reporting is asynchronous; poll up to 10s for all 4 traced services
ZIPKIN_SVCS=""
for _ in {1..10}; do
  ZIPKIN_SVCS="$(curl -fsS http://localhost:9411/api/v2/services 2>/dev/null || curl -fsS http://localhost:9411/api/v1/services 2>/dev/null || true)"
  if [[ "$ZIPKIN_SVCS" == *"composite-service"* && \
        "$ZIPKIN_SVCS" == *"employee-details"* && \
        "$ZIPKIN_SVCS" == *"employee-salary"* && \
        "$ZIPKIN_SVCS" == *"employee-rating"* ]]; then
    break
  fi
  sleep 1
done

for svc in "composite-service" "employee-details" "employee-salary" "employee-rating"; do
  if [[ "$ZIPKIN_SVCS" == *"$svc"* ]]; then
    pass "Zipkin recorded spans from $svc"
  else
    fail "Zipkin recorded spans from $svc" "Zipkin services response: $ZIPKIN_SVCS"
  fi
done

echo ""
echo "=========================================================="
echo " Summary: ${PASS_COUNT} passed, ${FAIL_COUNT} failed"
echo "=========================================================="
if [[ "$FAIL_COUNT" -gt 0 ]]; then
  exit 1
fi
