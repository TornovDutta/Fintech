# Fintech Microservices Ecosystem

A production-oriented, RESTful financial technology platform built on a **Microservices Architecture** using **Java 17, Spring Boot 3.2, Spring Cloud (Eureka, Gateway, OpenFeign), Spring Security (JWT), and MongoDB**. Designed with **loose coupling** (controller-to-interface-to-implementation), **ACID-aligned financial operations**, and a **Consistency-first (CP)** design philosophy suitable for core banking and fund transfer workloads.

---

## Table of Contents

1. [Architecture Overview](#architecture-overview)
2. [Why Microservices?](#why-microservices)
3. [Why This Project Is Better (Comparison with Other Projects)](#why-this-project-is-better-comparison-with-other-projects)
4. [How Every ACID Rule Is Applied](#how-every-acid-rule-is-applied)
5. [CAP Theorem: Why Consistency >> Availability](#cap-theorem-why-consistency--availability)
6. [Technology Stack](#technology-stack)
7. [Prerequisites](#prerequisites)
8. [Project Run Steps](#project-run-steps)
9. [API Documentation, Routes & Example Payloads](#api-documentation-routes--example-payloads)
10. [Project Structure](#project-structure)

---

## Architecture Overview

The ecosystem is decomposed into five specialized, loosely coupled services:

- **Discovery Server (`discovery-server`, Port `8761`):** Netflix Eureka service registry. Every microservice registers dynamically so services communicate by logical name rather than hardcoded host/port pairs.
- **API Gateway (`api-gateway`, Port `8080`):** Single entry point built on Spring Cloud Gateway. Handles centralized routing and validates JWT Bearer tokens via `AuthenticationFilter` before forwarding requests to protected services.
- **Auth Service (`auth-service`, Port `8081`):** Manages user persistence (`auth_db`), BCrypt password hashing, role-based authorities (`ROLE_ADMIN`, `ROLE_MANAGER`, `ROLE_USER`), and JWT token issuance.
- **Account Service (`account-service`, Port `8082`):** Manages bank account creation, account lookups, balance/currency inquiries, and balance updates (`account_db`).
- **Transaction Service (`transaction-service`, Port `8083`):** Orchestrates fund transfers and transaction history (`transaction_db`), communicating synchronously with Account Service via **OpenFeign**.

---

## Why Microservices?

Financial platforms handle workloads with very different scaling, security, and reliability requirements. A microservices architecture solves key limitations of a single-process monolith:

1. **Independent Scalability:** High-read/high-write paths (such as `transaction-service` during peak transfer hours) can scale horizontally without scaling `auth-service` or `discovery-server`.
2. **Fault Isolation:** An issue or restart in one domain does not bring down the entire platform. Eureka service discovery and gateway routing isolate service boundaries.
3. **Database-per-Service Isolation:** Each business service owns its own MongoDB database (`auth_db`, `account_db`, `transaction_db`), preventing tight schema coupling and accidental cross-domain data corruption.
4. **Security Boundary Separation:** Authentication and token issuance live in `auth-service`, while `api-gateway` enforces JWT verification centrally at the edge before requests reach `account-service` or `transaction-service`.
5. **Loose Coupling & Maintainability:** Each service separates HTTP controllers from business logic through explicit service interfaces (`AuthService`, `AccountService`, `TransactionService`) and implementation classes (`*ServiceImpl`), making components easy to test, swap, or extend.

---

## Why This Project Is Better (Comparison with Other Projects)

| Feature / Dimension | Typical Monolithic / Basic CRUD Fintech Apps | This Fintech Microservices Ecosystem |
| :--- | :--- | :--- |
| **Architecture** | Single tightly coupled codebase & shared database | 5 decoupled services with Eureka discovery & API Gateway |
| **Code Design (Coupling)** | Business logic mixed inside controllers or concrete classes | **Loose coupling**: Controllers depend on service interfaces (`*Service` -> `*ServiceImpl`) |
| **Security & Edge Auth** | Session-based or duplicated auth checks per endpoint | Centralized stateless **JWT** validation at `api-gateway` (`AuthenticationFilter`) + BCrypt in `auth-service` |
| **Inter-Service Calls** | Direct in-memory calls or hardcoded `RestTemplate` URLs | Declarative **OpenFeign** client (`AccountClient`) with Eureka load balancing (`lb://`) |
| **Configuration Management** | Hardcoded ports/URIs in `application.properties` | Externalized `.env` per service + Docker Compose env overrides |
| **Deployment** | Manual single-JAR deployment | Multi-stage **Dockerfiles** (non-root `appuser`) + `docker-compose.yml` with healthchecks |
| **API Documentation** | Minimal or undocumented endpoints | Integrated **Swagger / OpenAPI 3** UI on Gateway and every microservice |

---

## How Every ACID Rule Is Applied

In financial systems, preserving exact monetary state is non-negotiable. Each **ACID** property is addressed across the account and transaction flows:

1. **Atomicity (All-or-Nothing Execution):**
   - Balance updates in `AccountServiceImpl.updateBalance(...)` are annotated with `@Transactional` so each balance mutation commits or rolls back as an atomic unit.
   - In `TransactionServiceImpl.transfer(...)`, currency matching and sufficient-balance checks execute *before* any debit/credit occurs; if validation fails, no balance update or transaction record is persisted.
2. **Consistency (Valid State Transitions Only):**
   - `TransactionServiceImpl.transfer(...)` enforces business invariants before modifying state:
     - Source and destination accounts must share the same currency (`Cross-currency transfers are not supported yet`).
     - Source account balance must be greater than or equal to the transfer amount (`Insufficient balance`).
   - Request DTOs (`AccountRequest`, `TransferRequest`) use Bean Validation (`@Valid`) and `AuthServiceImpl` validates non-blank credentials, preventing invalid states from entering the database.
3. **Isolation (Safe Concurrent Operations):**
   - Each service owns an isolated MongoDB database (`auth_db`, `account_db`, `transaction_db`) and performs single-document atomic writes on `Account` and `Transaction` documents.
   - Inter-service balance mutations go through `AccountService` endpoints rather than direct shared-database writes, ensuring concurrent requests follow a single controlled path.
4. **Durability (Persistent Ledger):**
   - Committed accounts, users, and `COMPLETED` transaction records are persisted to MongoDB (`mongodb_data` Docker volume in containerized deployments), surviving service restarts and container recreations.

---

## CAP Theorem: Why Consistency >> Availability

According to the **CAP Theorem**, during a network partition, a distributed system must choose between **Consistency (C)** and **Availability (A)**.

In **fintech and core banking**, **Consistency is strictly prioritized over Availability (CP over AP)**:

- **Preventing Double-Spending & Negative Balances:** If a network partition or service outage prevents `transaction-service` from reaching `account-service`, serving a stale cached balance (Availability) could allow a user to spend the same funds twice.
- **Synchronous Verification:** `TransactionServiceImpl.transfer(...)` performs live, synchronous OpenFeign calls (`accountClient.getCurrency`, `accountClient.getBalance`, `accountClient.updateBalance`) against `account-service` before writing a `COMPLETED` transaction.
- **Fail-Fast Behavior:** If `account-service` or MongoDB is unreachable, the transfer fails immediately rather than accepting an unverified or inconsistent ledger entry. In finance, a temporarily rejected request is vastly safer than corrupted account balances.

---

## Technology Stack

- **Language:** Java 17+
- **Frameworks:** Spring Boot 3.2.4, Spring Cloud 2023.0.1 (Eureka, Gateway, OpenFeign), Spring Security
- **Authentication:** JSON Web Tokens (`jjwt 0.11.5`) & BCrypt
- **Database:** MongoDB (Spring Data MongoDB)
- **Containerization:** Docker & Docker Compose
- **API Docs:** Springdoc OpenAPI 2.4.0 (Swagger UI)
- **Build Tool:** Maven (Maven Wrapper included)

---

## Prerequisites

- **Option A (Recommended):** Docker & Docker Compose
- **Option B (Manual Local Run):**
  - Java Development Kit (JDK) 17 or higher
  - MongoDB running locally on `localhost:27017`

---

## Project Run Steps

### Option 1: Run with Docker Compose (Recommended)

Docker Compose builds all 5 microservices and starts them alongside a containerized MongoDB instance with healthchecks:

1. *(Optional)* To use an external MongoDB (e.g., MongoDB Atlas), copy `.env.docker.example` to `.env` in the root directory and fill in `MONGO_AUTH_URI`, `MONGO_ACCOUNT_URI`, and `MONGO_TRANSACTION_URI`. Otherwise, Docker Compose uses the internal `mongodb` container automatically.
2. Build and start all containers:
   ```bash
   docker-compose up --build -d
   ```
3. View logs:
   ```bash
   docker-compose logs -f
   ```
4. Stop all services (preserving database volume):
   ```bash
   docker-compose down
   ```

---

### Option 2: Run Manually (Local Development)

<<<<<<< HEAD
#### Step 1: Configure Environment Variables (`.env`)
Each microservice imports its local `.env` file (`spring.config.import=optional:file:.env[.properties]`). Ensure each service directory has a `.env` file (copied from its `.env.example`):
=======
### 1. Configure Environment Variables

Each microservice reads its configuration from a local `.env` file (via `spring.config.import=optional:file:.env[.properties]`). Copy each `.env.example` to `.env` before running manually (or adjust values as needed):

- `discovery-server/.env` (`SERVER_PORT=8761`)
- `api-gateway/.env` (`SERVER_PORT=8080`, `EUREKA_SERVER_URL=http://localhost:8761/eureka/`)
- `auth-service/.env` (`SERVER_PORT=8081`, `MONGO_URI=mongodb://localhost:27017/auth_db`, `EUREKA_SERVER_URL=http://localhost:8761/eureka/`)
- `account-service/.env` (`SERVER_PORT=8082`, `MONGO_URI=mongodb://localhost:27017/account_db`, `EUREKA_SERVER_URL=http://localhost:8761/eureka/`)
- `transaction-service/.env` (`SERVER_PORT=8083`, `MONGO_URI=mongodb://localhost:27017/transaction_db`, `EUREKA_SERVER_URL=http://localhost:8761/eureka/`)

> **Note:** For Docker Compose, optional MongoDB Atlas/DocumentDB overrides can be configured in a root `.env` file using `.env.docker.example` as a template.

### 2. Build the Project
>>>>>>> ab8deac77a403ee825ec066a03b36514f77afc8f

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
Ensure MongoDB is running on `localhost:27017`, then run the startup script (starts Discovery Server first, waits 15 seconds, then launches the remaining services):

<<<<<<< HEAD
- **PowerShell:**
  ```powershell
  .\start_all.ps1
  ```
- **Windows Command Prompt:**
  ```cmd
  start_all.bat
  ```
=======
### 3. Start the Microservices
>>>>>>> ab8deac77a403ee825ec066a03b36514f77afc8f

*(Alternatively, run `..\mvnw.cmd spring-boot:run` inside each service directory, starting `discovery-server` first.)*

---

## API Documentation, Routes & Example Payloads

### Dashboards & Swagger UI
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

### Authentication & Default Users
On startup, `auth-service` seeds default users in `auth_db` when the `users` collection is empty:
- `admin` / `admin123` (`ROLE_ADMIN`)
- `manager` / `manager123` (`ROLE_MANAGER`)
- `user` / `user123` (`ROLE_USER`)

<<<<<<< HEAD
=======
- **API Gateway Access:** `http://localhost:8080`
- **Eureka Service Dashboard:** `http://localhost:8761`

### Swagger UI Endpoints

Each microservice generates its own OpenAPI documentation:

- **API Gateway:** `http://localhost:8080/swagger-ui.html`
- **Auth Service:** `http://localhost:8081/swagger-ui/index.html`
- **Account Service:** `http://localhost:8082/swagger-ui/index.html`
- **Transaction Service:** `http://localhost:8083/swagger-ui/index.html`

## Core API Routes

Requests should primarily be routed through the API Gateway (`http://localhost:8080`), which maps paths as follows:

- `/api/auth/**` -> Auth Service (Public)
- `/api/accounts/**` -> Account Service (Requires `Authorization: Bearer <token>`)
- `/api/transactions/**` -> Transaction Service (Requires `Authorization: Bearer <token>`)

### Authentication & Default Users

On startup, the Auth Service seeds default users in `auth_db` (when the `users` collection is empty):

- `admin` / `admin123` (`ROLE_ADMIN`)
- `manager` / `manager123` (`ROLE_MANAGER`)
- `user` / `user123` (`ROLE_USER`)

>>>>>>> ab8deac77a403ee825ec066a03b36514f77afc8f
Calling `POST /api/auth/login` with a new username automatically registers the user with `ROLE_USER` and returns a JWT token.

### Example Payloads

<<<<<<< HEAD
**1. Login / Register (`POST http://localhost:8080/api/auth/login`)**
=======
**Login / Register (Auth Service):**
>>>>>>> ab8deac77a403ee825ec066a03b36514f77afc8f
```json
{
  "username": "user",
  "password": "user123"
}
```

<<<<<<< HEAD
**2. Create Account (`POST http://localhost:8080/api/accounts`)**
=======
**Create Account (Account Service):**
>>>>>>> ab8deac77a403ee825ec066a03b36514f77afc8f
```json
{
  "customerName": "John Doe",
  "currency": "USD",
  "initialBalance": 1000.00
}
```

**3. Transfer Funds (`POST http://localhost:8080/api/transactions/transfer`)**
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
├── api-gateway/           # Spring Cloud Gateway + JWT AuthenticationFilter (Port 8080)
├── auth-service/          # Auth controller, AuthService interface/impl, JWT & MongoDB (Port 8081)
├── account-service/       # Account controller, AccountService interface/impl, MongoDB (Port 8082)
├── transaction-service/   # Transaction controller, TransactionService interface/impl, OpenFeign (Port 8083)
├── docker-compose.yml     # Full containerized stack + MongoDB
├── .env.docker.example    # Optional external MongoDB URI overrides for Docker
├── start_all.ps1          # PowerShell startup script
├── start_all.bat          # Windows Batch startup script
└── pom.xml                # Parent Maven multi-module POM
```
