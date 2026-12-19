# Employee Microservices

Proof-of-concept Spring Boot 1.5 / Spring Cloud microservice architecture demonstrating service discovery (Eureka), centralized configuration (Spring Cloud Config), circuit breakers (Hystrix + Turbine), distributed tracing (Sleuth + Zipkin), and composite aggregation.

![Architecture](https://user-images.githubusercontent.com/28925814/31579573-b1de33e6-b156-11e7-97cf-fb549ae7ef20.png)

## Services Overview

| Core Services | Port | Support Services | Port |
| :--- | :--- | :--- | :--- |
| `Employee-Details` (`employee-details`) | `1111` | `eureka-server` | `8761` |
| `Employee-Salaries` (`employee-salary`) | `2222` | `config-service` (`config-server`) | `8888` |
| `Employee-Ratings` (`employee-rating`) | `3333` | `turbine-service` (`turbine-server`) | `8989` |
| `Employee-Composite` (`composite-service`) | `1234` | `zipkin-service` (`zipkin-server`) | `9411` |

---

## Quick Start (Unified Docker Compose)

### Prerequisites
- **JDK 8** (`java -version` -> `1.8.x`) & **Maven 3.x** (`mvn -version`)
- **Docker** (Docker Desktop or Colima with at least 2 GB RAM; `arm64` and `amd64` supported)
- **Docker Compose v2** (`docker compose version`)

### 1. Build All 8 Microservice JARs
From the `microservices/` directory (or from the parent harness directory using `bash microservices/mvn-all.sh`):

```bash
./mvn-all.sh
```
*(Runs `mvn clean package -DskipTests` across all 4 support services and all 4 core services.)*

### 2. Build Container Images & Start All Services
From the `microservices/` directory (or from the parent `spring-boot-migration-harness/` directory, which includes `microservices/docker-compose.yml`):

```bash
docker compose up --build -d --wait
```

`--wait` brings containers up in health-checked dependency order:
1. `eureka-server` & `config-server` (serving `docker/config-repo/application.yml` via `native` profile)
2. `zipkin-server` & `turbine-server`
3. `employee-rating`, `employee-details`, & `employee-salary`
4. `composite-service`

### 3. Check Container Status & Logs

```bash
docker compose ps
docker compose logs -f composite-service
```

### 4. Verify Endpoints & UIs

#### Browser Dashboards
| Service | URL | Description |
| :--- | :--- | :--- |
| **Eureka Registry** | http://localhost:8761 | Registered service instances |
| **Config Server** | http://localhost:8888/employee-details/default | Centralized properties served to clients |
| **Zipkin UI** | http://localhost:9411 | Distributed trace waterfall & service graph |
| **Hystrix Dashboard** | http://localhost:8989/hystrix | Monitor stream `http://localhost:8989/turbine.stream` |

#### Automated Smoke Test Suite
Run all health, Eureka registration, REST contract, `@RefreshScope`, circuit-breaker fallback, composite mashup, and Zipkin trace assertions in one command:

```bash
./smoke-test.sh
```

#### Individual `curl` Checks
```bash
# Aggregated response from Salary + Details + Rating via Eureka & Ribbon
curl -fsS http://localhost:1234/composite/1

# Trigger chained Sleuth spans across services and list traced services in Zipkin
curl -fsS http://localhost:1234/zipkin-test
curl -fsS http://localhost:9411/api/v1/services

# Verify Spring Cloud Config @RefreshScope property injection
curl -fsS http://localhost:1111/employees/67

# Verify Hystrix @HystrixCommand circuit-breaker fallback
curl -fsS http://localhost:1111/employees/999
```

### 5. Stop the Stack

```bash
docker compose down
```

---

## Docker Configuration Layout
- `docker-compose.yml` — Unified 8-service Compose definition with health checks and bridge network (`micro-net`).
- `docker/Dockerfile` — Multi-arch (`arm64`/`amd64`) `eclipse-temurin:8-jre` runtime image with compact JVM memory settings (`-Xmx80m -XX:TieredStopAtLevel=1 -XX:+UseSerialGC`) so all 8 JVMs fit within a 2 GB Docker VM.
- `docker/config-repo/application.yml` — Native Config Server properties overriding legacy `192.168.99.100` endpoints with Docker DNS names (`eureka-server`, `zipkin-server`).
- `docker/logback-console.xml` — Console logging configuration preserving `[X-B3-TraceId, X-B3-SpanId]` MDC fields without legacy TCP socket timeouts.

## Authors & License
Original PoC by **Siddharth Barahalikar** (MIT License).
