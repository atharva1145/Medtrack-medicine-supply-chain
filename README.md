# MedTrack — Medicine Availability & Supply Chain Monitoring

> **Scope & Feasibility Notice:** MedTrack is a **supply chain coordination and medicine availability network** connecting pharmacies, hospitals, distributors, and patients. It is **not** a prescription validation or medicine authentication authority.

## Architecture

Multi-module Spring Boot (`3.4.1`, Java 21 bytecode) modular services + React/TypeScript/Leaflet (OpenStreetMap) UI:

- `backend/medtrack-common`: Shared geo utilities (Haversine distance), HS256 JWT authentication & facility-scoped role security (`SecurityConfig`, `JwtTokenProvider`, `SecurityContextHelper`), domain events (`InMemoryDomainEventPublisher` for `dev` / `RabbitDomainEventPublisher` for `prod`), and caching (`ConcurrentMapCacheManager` for `dev` / `RedisCacheManager` for `prod`).
- `backend/medtrack-user-pharmacy`: Pharmacy, hospital, distributor, and user registration; JWT login & demo persona discovery (`/api/auth/login`, `/api/auth/register`, `/api/auth/demo-accounts`); nearby search; OpenStreetMap Nominatim geocoding (`OsmGeocodingService`).
- `backend/medtrack-catalog`: Standardized medicine catalog with **WHO ATC** codes, **CDSCO** schedule/NLEM metadata, bulk CSV importer (`/api/medicines/import/csv`, `/api/medicines/import/sample-dataset`), and **OpenFDA** drug labeling reference client (`OpenFdaClientService` — explicitly marked as US reference metadata, not Indian stock availability).
- `backend/medtrack-inventory-batch`: Multi-batch stock management, FEFO auto-dispense (`/api/organizations/{id}/dispense`), immutable `BatchAuditEvent` ledger, split-batch lineage (`parentBatchId`), batch-number traceability, lineage-wide recall quarantine (`/api/batches/recall/{batchNumber}`), and cached location-based availability search.
- `backend/medtrack-transfer`: Inter-pharmacy stock transfer workflow (`REQUESTED` → `APPROVED` → `IN_TRANSIT` → `COMPLETED`) and the **Expiry-Aware Redistribution Engine** pairing expiring surplus batches with nearby shortage facilities.
- `backend/medtrack-notification-forecast`: Exponential smoothing + trend **demand forecasting**, **regional shortage detection** across city clusters, scheduled supply scans, async **low-stock / expiry / recall / transfer alerts**, and real-time SSE streaming (`GET /api/alerts/stream`).
- `backend/medtrack-app`: Executable application wiring all 5 modular services, Flyway schema migrations (`db/migration/V1__init_schema.sql` with `hibernate.ddl-auto: validate`), Swagger UI (`/swagger-ui.html`), Actuator (`/actuator/health`), and `SyntheticDataSeeder` (demo accounts use password `medtrack123`).

## Quick Start (Local `dev` profile — Zero External Dependencies)

The default `dev` profile uses H2 in-memory storage (migrated via Flyway), in-memory Spring caches, and in-memory domain events so you can run everything without Docker, PostgreSQL, Redis, or RabbitMQ.

### 1. Run Backend Tests & Start Server

```powershell
mvn -f backend/pom.xml test
mvn -f backend/medtrack-app/pom.xml spring-boot:run
```

Backend runs at `http://localhost:8080` (Swagger UI at `http://localhost:8080/swagger-ui.html`).

### 2. Test & Run Frontend

```powershell
cd frontend
npm install
npm test
npm run dev
```

Frontend runs at `http://localhost:5173` and proxies `/api/*` to `http://localhost:8080`.

## Production Stack (`prod` profile via Docker Compose)

Runs **PostgreSQL 16**, **Redis 7**, **RabbitMQ 3**, **Spring Boot (`prod` profile)**, and **Nginx + React**:

```bash
docker compose up --build
```

- Web UI: `http://localhost:3000`
- Backend API & Swagger: `http://localhost:8080/swagger-ui.html`
- RabbitMQ Management: `http://localhost:15672` (`guest` / `guest`)
