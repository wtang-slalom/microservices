# Employee Microservices (Spring Boot 4.0.11 / JDK 21)

Modernized Spring Boot `4.0.11` / Spring Cloud `2025.1.6` / JDK 21 microservice architecture demonstrating service discovery (Eureka), centralized configuration (`spring.config.import` + Spring Cloud Config), circuit breakers (Resilience4j + Actuator), distributed tracing (Micrometer Tracing Brave B3/W3C + Zipkin v2), and declarative `@HttpExchange` composite aggregation on Red Hat `ubi9/openjdk-21-runtime`.

![Architecture](https://user-images.githubusercontent.com/28925814/31579573-b1de33e6-b156-11e7-97cf-fb549ae7ef20.png)

## Services Overview

| Core Services | Port | Support Services | Port |
| :--- | :--- | :--- | :--- |
| `Employee-Details` (`employee-details`) | `1111` | `eureka-server` | `8761` |
| `Employee-Salaries` (`employee-salary`) | `2222` | `config-service` (`config-server`) | `8888` |
| `Employee-Ratings` (`employee-rating`) | `3333` | `openzipkin/zipkin` (`zipkin-server`) | `9411` |
| `Employee-Composite` (`composite-service`) | `1234` | *(Netflix Turbine retired -> Resilience4j `/actuator/circuitbreakers`)* | — |

---

## Quick Start (Unified Docker Compose)

### Prerequisites
- **JDK 21** (`java -version` -> `21.x`) & **Maven 3.9+** (`mvn -version`)
- **Docker** (Docker Desktop or Colima with at least 2 GB RAM; `arm64` and `amd64` supported)
- **Docker Compose v2** (`docker compose version`)

### 1. Build & Test All 6 Java Microservice JARs
From the `microservices/` directory (or from the parent harness directory using `bash microservices/mvn-all.sh`):

```bash
./mvn-all.sh "clean verify"
```
*(Or `./mvn-all.sh` to run `clean package -DskipTests` across `config-service`, `eureka-server`, `Employee-Ratings`, `Employee-Details`, `Employee-Salaries`, and `Employee-Composite`.)*

### 2. Build Container Images & Start All Services
From the `microservices/` directory (or from the parent `spring-boot-migration-harness/` directory, which includes `microservices/docker-compose.yml`):

```bash
docker compose up --build -d --wait --remove-orphans
```

`--wait` brings the 7 containers up in health-checked dependency order:
1. `eureka-server`, `config-server` (serving `docker/config-repo/application.yml` via `native` profile), & `zipkin-server` (`openzipkin/zipkin:latest`)
2. `employee-rating`, `employee-details`, & `employee-salary`
3. `composite-service`

### 3. Check Container Status & Structured JSON Logs

```bash
docker compose ps
docker compose logs -f composite-service
```

### 4. Verify Endpoints & UIs

#### Browser Dashboards & Actuator Endpoints
| Service | URL | Description |
| :--- | :--- | :--- |
| **Eureka Registry** | http://localhost:8761 | Registered service instances |
| **Config Server** | http://localhost:8888/employee-details/default | Centralized properties served to clients |
| **Zipkin UI** | http://localhost:9411 | Distributed trace waterfall & service graph |
| **Circuit Breakers** | http://localhost:1111/actuator/circuitbreakers | Resilience4j state & metrics (replaces Turbine) |

#### Automated Smoke Test Suite
Run all health, Eureka registration, REST contract, trailing-slash compatibility, `@RefreshScope`, Resilience4j fallback + Actuator telemetry, composite mashup, and Zipkin v2 trace assertions in one command:

```bash
./smoke-test.sh
```

#### Individual `curl` Checks
```bash
# Aggregated response from Salary + Details + Rating via Eureka & @LoadBalanced RestClient/@HttpExchange
curl -fsS http://localhost:1234/composite/1

# Trigger chained Micrometer Tracing spans across services and list traced services in Zipkin
curl -fsS http://localhost:1234/zipkin-test
curl -fsS http://localhost:9411/api/v2/services

# Verify Spring Cloud Config @RefreshScope property injection
curl -fsS http://localhost:1111/employees/67

# Verify Resilience4j @CircuitBreaker fallback & Actuator state
curl -fsS http://localhost:1111/employees/999
curl -fsS http://localhost:1111/actuator/circuitbreakers
```

### 5. Stop the Stack

```bash
docker compose down
```

---

## Container & OpenShift 4.22 Layout
- `docker-compose.yml` — Unified 7-service Compose definition (`ubi9/openjdk-21-runtime` + `openzipkin/zipkin`) with `/actuator/health/readiness` health checks and compact JVM settings (`x-jvm21-env`) fitting comfortably inside a 2 GB Docker VM.
- `docker/Dockerfile.jdk21` & per-service `Containerfile` — Red Hat `registry.access.redhat.com/ubi9/openjdk-21-runtime` non-root (`USER 185`) images.
- `**/k8s/deployment.yaml` — OpenShift 4.22 manifests with `/actuator/health/liveness` & `/actuator/health/readiness` probes and namespace-relative service DNS names.
- `docker/config-repo/application.yml` — Native Config Server properties overriding legacy `192.168.99.100` endpoints with container DNS names (`eureka-server`, `zipkin-server`).

## Authors & License
Original PoC by **Siddharth Barahalikar** (MIT License). Migrated to Spring Boot `4.0.11` / JDK 21.
