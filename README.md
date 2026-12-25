# Fintech Microservices Ecosystem

A RESTful financial technology platform built on a **Microservices Architecture** using **Java 17, Spring Boot 3.2, Spring Cloud (Eureka, Gateway, OpenFeign), Spring Security (JWT), and MongoDB**. The platform is engineered with **loose coupling** (controller-to-interface-to-implementation), **ACID-aligned financial operations**, and a **Consistency-first (CP)** design suitable for core banking and fund transfer workloads.

---

## Table of Contents

1. [Architecture Overview](#architecture-overview)
2. [Why Microservices](#why-microservices)
3. [Comparison with Traditional Monolithic Applications](#comparison-with-traditional-monolithic-applications)
4. [ACID Compliance in Financial Operations](#acid-compliance-in-financial-operations)
5. [CAP Theorem: Consistency Over Availability](#cap-theorem-consistency-over-availability)
6. [Technology Stack](#technology-stack)
7. [Prerequisites](#prerequisites)
8. [Setup and Execution](#setup-and-execution)
9. [API Reference and Endpoints](#api-reference-and-endpoints)
10. [Project Structure](#project-structure)
11. [Future Scope](#future-scope)

---

## Architecture Overview

The system is decomposed into five specialized, loosely coupled services:

| Service | Port | Responsibility |
| :--- | :--- | :--- |
| **Discovery Server** (`discovery-server`) | `8761` | Netflix Eureka service registry enabling dynamic service discovery without hardcoded host/port bindings. |
| **API Gateway** (`api-gateway`) | `8080` | Single external entry point built on Spring Cloud Gateway. Handles centralized routing and JWT Bearer validation via `AuthenticationFilter`. |
| **Auth Service** (`auth-service`) | `8081` | Manages user persistence (`auth_db`), BCrypt password hashing, role-based authorities (`ROLE_ADMIN`, `ROLE_MANAGER`, `ROLE_USER`), and JWT token issuance. |
| **Account Service** (`account-service`) | `8082` | Manages bank account creation, account lookups, balance/currency inquiries, and balance updates (`account_db`). |
| **Transaction Service** (`transaction-service`) | `8083` | Orchestrates fund transfers and transaction history (`transaction_db`), communicating synchronously with Account Service via **OpenFeign**. |

---

## Why Microservices

Financial platforms process workloads with distinct scaling, security, and reliability requirements. A microservices architecture addresses the structural limitations of a single-process monolith:

1. **Independent Scalability:** High-throughput paths (such as `transaction-service` during peak transfer periods) can scale horizontally without scaling `auth-service` or `discovery-server`.
2. **Fault Isolation:** A failure or redeployment in one domain does not bring down the entire platform. Eureka service discovery and gateway routing isolate service boundaries.
3. **Database-per-Service Isolation:** Each business service owns its own MongoDB database (`auth_db`, `account_db`, `transaction_db`), preventing schema coupling and cross-domain data corruption.
4. **Centralized Security Boundary:** Authentication and token issuance are isolated in `auth-service`, while `api-gateway` enforces JWT verification centrally at the edge before forwarding requests to `account-service` or `transaction-service`.
5. **Loose Coupling and Maintainability:** Every business service separates HTTP controllers from business logic through explicit service interfaces (`AuthService`, `AccountService`, `TransactionService`) and implementation classes (`*ServiceImpl`), enabling clean unit testing and modular replacement.

---

## Comparison with Traditional Monolithic Applications

| Dimension | Typical Monolithic / Basic CRUD Apps | This Fintech Microservices Ecosystem |
| :--- | :--- | :--- |
| **Architecture** | Single tightly coupled codebase and shared database | Five decoupled services with Eureka discovery and API Gateway |
| **Code Design** | Business logic embedded in controllers or concrete classes | **Loose coupling**: Controllers depend on service interfaces (`*Service` -> `*ServiceImpl`) |
| **Security Model** | Session-based or duplicated auth checks per endpoint | Centralized stateless **JWT** validation at `api-gateway` (`AuthenticationFilter`) + BCrypt in `auth-service` |
| **Inter-Service Calls** | Direct in-memory calls or hardcoded `RestTemplate` URLs | Declarative **OpenFeign** client (`AccountClient`) with Eureka load balancing (`lb://`) |
| **Configuration** | Hardcoded ports and URIs in `application.properties` | Externalized `.env` per service and Docker Compose environment overrides |
| **Deployment** | Manual single-JAR deployment | Multi-stage **Dockerfiles** (non-root `appuser`) and `docker-compose.yml` with healthchecks |
| **API Documentation** | Minimal or undocumented endpoints | Integrated **Swagger / OpenAPI 3** UI on Gateway and every microservice |

---

## ACID Compliance in Financial Operations

In financial systems, maintaining exact monetary state is critical. Each **ACID** property is enforced across the account and transaction workflows:

1. **Atomicity (All-or-Nothing Execution)**
   - Balance updates in `AccountServiceImpl.updateBalance(...)` are annotated with `@Transactional` so each balance mutation commits or rolls back as an atomic unit.
   - In `TransactionServiceImpl.transfer(...)`, currency matching and sufficient-balance checks execute before any debit or credit is applied. If validation fails, no balance update or transaction record is persisted.

2. **Consistency (Valid State Transitions Only)**
   - `TransactionServiceImpl.transfer(...)` enforces business invariants before modifying state:
     - Source and destination accounts must share the same currency (`Cross-currency transfers are not supported yet`).
     - Source account balance must be greater than or equal to the transfer amount (`Insufficient balance`).
   - Request DTOs (`AccountRequest`, `TransferRequest`) enforce Bean Validation (`@Valid`), and `AuthServiceImpl` rejects blank credentials before persistence or authentication.

3. **Isolation (Controlled Concurrent Access)**
   - Each service owns an isolated MongoDB database (`auth_db`, `account_db`, `transaction_db`) and executes single-document atomic writes on `Account` and `Transaction` records.
   - Inter-service balance mutations flow exclusively through `AccountService` endpoints rather than direct shared-database writes.

4. **Durability (Persistent Ledger)**
   - Committed users, accounts, and `COMPLETED` transaction records are persisted to MongoDB (backed by the `mongodb_data` Docker volume in containerized deployments), surviving service restarts and container recreations.

---

## CAP Theorem: Consistency Over Availability

Under the **CAP Theorem**, during a network partition, a distributed system must choose between **Consistency (C)** and **Availability (A)**.

In **fintech and core banking**, **Consistency is strictly prioritized over Availability (CP over AP)**:

- **Preventing Double-Spending and Negative Balances:** If a network partition or service outage prevents `transaction-service` from reaching `account-service`, serving a stale cached balance (Availability) could allow a user to spend the same funds twice.
- **Synchronous Verification:** `TransactionServiceImpl.transfer(...)` performs live, synchronous OpenFeign calls (`accountClient.getCurrency`, `accountClient.getBalance`, `accountClient.updateBalance`) against `account-service` prior to recording a `COMPLETED` transaction.
- **Fail-Fast Behavior:** If `account-service` or MongoDB is unreachable, the transfer fails immediately rather than accepting an unverified ledger entry. In financial systems, rejecting a request temporarily is preferable to corrupting account balances.

---

## Technology Stack

- **Language:** Java 17+
- **Frameworks:** Spring Boot 3.2.4, Spring Cloud 2023.0.1 (Eureka, Gateway, OpenFeign), Spring Security
- **Authentication:** JSON Web Tokens (`jjwt 0.11.5`) and BCrypt
- **Database:** MongoDB (Spring Data MongoDB)
- **Containerization:** Docker and Docker Compose
- **API Documentation:** Springdoc OpenAPI 2.4.0 (Swagger UI)
- **Build Tool:** Maven (Maven Wrapper included)

---

## Prerequisites

- **Docker Deployment (Recommended):** Docker and Docker Compose
- **Local Manual Execution:**
  - Java Development Kit (JDK) 17 or higher
  - MongoDB running locally on `localhost:27017`

---

## Setup and Execution

### Option 1: Docker Compose (Recommended)

Docker Compose builds all five microservices and starts them alongside a containerized MongoDB instance with healthchecks:

1. *(Optional)* To use an external MongoDB (such as MongoDB Atlas), copy `.env.docker.example` to `.env` in the root directory and configure `MONGO_AUTH_URI`, `MONGO_ACCOUNT_URI`, and `MONGO_TRANSACTION_URI`. Otherwise, Docker Compose defaults to the internal `mongodb` container.
2. Build and start all containers:
   ```bash
   docker-compose up --build -d
   ```
3. Inspect service logs:
   ```bash
   docker-compose logs -f
   ```
4. Stop all services while preserving database data:
   ```bash
   docker-compose down
   ```

### Option 2: Manual Local Execution

#### Step 1: Configure Environment Variables

Each microservice loads its local `.env` file (`spring.config.import=optional:file:.env[.properties]`). Copy each `.env.example` to `.env` in its respective service directory:

- `discovery-server/.env`
  ```properties
  SERVER_PORT=8761
  ```
- `api-gateway/.env`
  ```properties
  SERVER_PORT=8080
  EUREKA_SERVER_URL=http://localhost:8761/eureka/
  ```
- `auth-service/.env`
  ```properties
  SERVER_PORT=8081
  MONGO_URI=mongodb://localhost:27017/auth_db
  EUREKA_SERVER_URL=http://localhost:8761/eureka/
  ```
- `account-service/.env`
  ```properties
  SERVER_PORT=8082
  MONGO_URI=mongodb://localhost:27017/account_db
  EUREKA_SERVER_URL=http://localhost:8761/eureka/
  ```
- `transaction-service/.env`
  ```properties
  SERVER_PORT=8083
  MONGO_URI=mongodb://localhost:27017/transaction_db
  EUREKA_SERVER_URL=http://localhost:8761/eureka/
  ```

#### Step 2: Build the Project

- **Windows:**
  ```cmd
  .\mvnw.cmd clean package -DskipTests
  ```
- **Linux / macOS:**
  ```bash
  ./mvnw clean package -DskipTests
  ```

#### Step 3: Start All Microservices

Ensure MongoDB is running on `localhost:27017`, then run the startup script (launches Discovery Server first, waits 15 seconds, and starts the remaining services):

- **PowerShell:**
  ```powershell
  .\start_all.ps1
  ```
- **Windows Command Prompt:**
  ```cmd
  start_all.bat
  ```

*(Alternatively, run `..\mvnw.cmd spring-boot:run` inside each service directory, starting `discovery-server` first.)*

---

## API Reference and Endpoints

### Dashboards and Swagger UI

- **API Gateway:** `http://localhost:8080`
- **Eureka Dashboard:** `http://localhost:8761`
- **Swagger UI (Gateway):** `http://localhost:8080/swagger-ui.html`
- **Swagger UI (Auth Service):** `http://localhost:8081/swagger-ui/index.html`
- **Swagger UI (Account Service):** `http://localhost:8082/swagger-ui/index.html`
- **Swagger UI (Transaction Service):** `http://localhost:8083/swagger-ui/index.html`

### Gateway Routes

- `/api/auth/**` -> Auth Service *(Public)*
- `/api/accounts/**` -> Account Service *(Requires `Authorization: Bearer <token>`)*
- `/api/transactions/**` -> Transaction Service *(Requires `Authorization: Bearer <token>`)*

### Authentication and Default Users

On startup, `auth-service` seeds default users in `auth_db` when the `users` collection is empty:

- `admin` / `admin123` (`ROLE_ADMIN`)
- `manager` / `manager123` (`ROLE_MANAGER`)
- `user` / `user123` (`ROLE_USER`)

Calling `POST /api/auth/login` with a new username automatically registers the user with `ROLE_USER` and returns a JWT token.

### Example Payloads

**Login / Register (`POST http://localhost:8080/api/auth/login`)**
```json
{
  "username": "user",
  "password": "user123"
}
```

**Create Account (`POST http://localhost:8080/api/accounts`)**
```json
{
  "customerName": "John Doe",
  "currency": "USD",
  "initialBalance": 1000.00
}
```

**Transfer Funds (`POST http://localhost:8080/api/transactions/transfer`)**
```json
{
  "sourceAccountId": "account_id_1",
  "destinationAccountId": "account_id_2",
  "amount": 150.50
}
```

---

## Project Structure

```text
fintech-microservices/
├── discovery-server/      # Eureka service registry (Port 8761)
├── api-gateway/           # Spring Cloud Gateway and JWT AuthenticationFilter (Port 8080)
├── auth-service/          # AuthController, AuthService interface/impl, JWT, and MongoDB (Port 8081)
├── account-service/       # AccountController, AccountService interface/impl, and MongoDB (Port 8082)
├── transaction-service/   # TransactionController, TransactionService interface/impl, OpenFeign (Port 8083)
├── docker-compose.yml     # Containerized stack and MongoDB configuration
├── .env.docker.example    # Optional external MongoDB URI overrides for Docker
├── start_all.ps1          # PowerShell startup script
├── start_all.bat          # Windows Batch startup script
└── pom.xml                # Parent Maven multi-module POM
```

---

## Future Scope

- **Distributed Saga Pattern:** Introduce event-driven Saga orchestration or choreography (via Kafka or RabbitMQ) with compensating transactions to handle partial failures across `transaction-service` and `account-service`.
- **Transfer Idempotency:** Support client-supplied idempotency keys on `POST /api/transactions/transfer` to guarantee safe retries without duplicate debits.
- **Fault Tolerance and Circuit Breaking:** Add Resilience4j circuit breakers, retries, and rate limiters on OpenFeign clients and API Gateway routes.
- **Enhanced Security and Token Lifecycle:** Externalize JWT secrets into environment variables, add refresh/revocation token flows, and enforce role-based authorization on downstream endpoints.
- **Multi-Currency Support:** Integrate an exchange-rate provider to enable cross-currency fund transfers.
- **Observability and Distributed Tracing:** Add Spring Boot Actuator, Prometheus/Grafana metrics, and OpenTelemetry/Zipkin tracing across all services.
- **Automated Testing and CI/CD:** Implement integration tests using Testcontainers (MongoDB) and automated build/test pipelines.
