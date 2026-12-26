# Campus Equipment Lending

Spring Boot Lab 02 REST API for managing campus lending desks (`LendingDeskProfile`) and the individual equipment units each desk owns (`EquipmentItem`).

## Architecture & Packages

Base package: `edu.sst.campusequipmentlending`  
Entry point: `CampusEquipmentLendingApplication`

| Layer | Package | Classes |
|---|---|---|
| Entity | `entity` | `LendingDeskProfile`, `EquipmentItem` |
| Repository | `repository` | `LendingDeskProfileRepository`, `EquipmentItemRepository` |
| DTO | `dto` | `LendingDeskProfile{CreateRequest,ReplaceRequest,PatchRequest,Response}`, `EquipmentItem{CreateRequest,ReplaceRequest,PatchRequest,Response}` |
| Service | `service` | `LendingDeskProfileService`, `EquipmentItemService` |
| Controller | `controller` | `LendingDeskProfileController`, `EquipmentItemController` |

- Each `EquipmentItem` belongs to one `LendingDeskProfile` via a `@ManyToOne` JPA relationship (`owner_id` foreign key).
- Contact emails on `LendingDeskProfile` are unique (enforced at the database level and checked case-insensitively in the service layer).
- Tags are stored in separate collection tables (`lending_desk_profile_tags`, `equipment_item_tags`) and queried with bound-parameter JPQL (`SELECT DISTINCT ... WHERE LOWER(t) = LOWER(:tag)`).
- JPA entities never leave the persistence/service layers; all controllers accept request DTOs and return response DTOs.
- Authentication, pagination, and global error handlers are intentionally outside the scope of Lab 02. Error responses use Spring's `ResponseStatusException` (`400`, `404`, `409`) and Jakarta Bean Validation (`@Valid`).

## Prerequisites

- Java 17 or newer (verified with JDK 25.0.3)
- Maven 3.9+
- Optional: Docker Desktop (only if running PostgreSQL instead of the default file-backed H2 database)

## Setup & Database Configuration

### Default: Persistent File-Backed H2 (Zero Setup)

By default, `src/main/resources/application.properties` configures a file-backed H2 relational database stored under `./data/campus-equipment-lending`:

```properties
spring.datasource.url=${SPRING_DATASOURCE_URL:jdbc:h2:file:./data/campus-equipment-lending;DB_CLOSE_DELAY=-1;WRITE_DELAY=0}
spring.jpa.hibernate.ddl-auto=${SPRING_JPA_HIBERNATE_DDL_AUTO:update}
```

`WRITE_DELAY=0` flushes every commit directly to disk so records survive even abrupt process termination as well as clean restarts.

Records persist on disk across application restarts without requiring an external database server.

### Optional: PostgreSQL

1. Start PostgreSQL using the included `docker-compose.yml`:
   ```bash
   docker compose up -d
   ```
2. Run the app with the `postgres` Spring profile:
   ```bash
   mvn spring-boot:run -Dspring-boot.run.profiles=postgres
   ```

Override connection settings at any time with `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, and `SPRING_JPA_HIBERNATE_DDL_AUTO`.

## Running & Testing

```bash
# Run automated integration and restart-persistence tests
mvn test

# Start the application on http://localhost:8080
mvn spring-boot:run

# Package and run the JAR
mvn package -DskipTests
java -jar target/campus-equipment-lending-0.0.1-SNAPSHOT.jar
```

## API Endpoints

### Lending Desk Profiles (`/api/profiles`)

| Method | Path | Controller Method | Success Status |
|---|---|---|---|
| `POST` | `/api/profiles` | `create` | `201 Created` |
| `GET` | `/api/profiles` | `findAll` | `200 OK` |
| `GET` | `/api/profiles/{id}` | `findById` | `200 OK` |
| `PUT` | `/api/profiles/{id}` | `replace` | `200 OK` |
| `PATCH` | `/api/profiles/{id}` | `patch` | `200 OK` |
| `GET` | `/api/profiles/search?tag={tag}` | `searchByTag` | `200 OK` |

### Equipment Items (`/api/listings`)

| Method | Path | Controller Method | Success Status |
|---|---|---|---|
| `POST` | `/api/listings` | `create` | `201 Created` |
| `GET` | `/api/listings` | `findAll` | `200 OK` |
| `GET` | `/api/listings/{id}` | `findById` | `200 OK` |
| `PUT` | `/api/listings/{id}` | `replace` | `200 OK` |
| `PATCH` | `/api/listings/{id}` | `patch` | `200 OK` |
| `GET` | `/api/listings/search?tag={tag}` | `searchByTag` | `200 OK` |
| `GET` | `/api/listings/by-owner/{ownerId}` | `findByOwnerId` | `200 OK` |

### Status Code Policy

- `201 Created` — resource created successfully
- `200 OK` — read, list, search (returns `[]` when no matches), or update succeeded
- `400 Bad Request` — invalid input (blank/missing required fields, invalid email, blank tags, blank/missing `tag` query param, or explicit `null` in `PATCH`)
- `404 Not Found` — profile, listing, or owning profile does not exist
- `409 Conflict` — contact email already belongs to another `LendingDeskProfile` (case-insensitive)

## DTO Decisions & Explicit `null` Handling

- **Separate DTOs per operation**:
  - `CreateRequest` and `ReplaceRequest` are Java records with `@NotBlank`, `@Email`, `@Size`, and `@NotNull` constraints requiring the full editable state.
  - `PatchRequest` is a POJO that tracks field presence booleans (`nameProvided`, `emailProvided`, `descriptionProvided`, `tagsProvided`, `ownerIdProvided`) inside its setters. This distinguishes an **omitted** JSON field from a field **explicitly set to `null`**.
  - `Response` records expose only API contract fields (`id`, `name`, `email`, `description`, `tags` for profiles; `id`, `name`, `description`, `tags`, `ownerId` for listings), preventing JPA entity leakage.
- **`PUT` vs `PATCH`**:
  - `PUT` replaces the full editable state while preserving the generated `id`.
  - `PATCH` updates only the fields present in the JSON payload and leaves omitted fields unchanged.
- **Explicit `null` in `PATCH`**:
  - Because every field on both resources is required (non-nullable at the database schema level), explicitly sending `null` (e.g., `{"name": null}` or `{"ownerId": null}`) is rejected with **`400 Bad Request`** and leaves the persisted record unmodified.
- **Case-insensitive email uniqueness**:
  - Updating a profile with its own email (even with changed casing) succeeds; using another profile's email returns **`409 Conflict`**.
- **Tag normalization and search**:
  - Tags are trimmed and stored in a `LinkedHashSet`. Search queries match complete tags case-insensitively and return each matching record once via `SELECT DISTINCT`.

## Sample Walkthrough (`curl`)

```bash
# 1. Create Media Lab Lending Desk
curl -i -X POST http://localhost:8080/api/profiles \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Media Lab Lending Desk",
    "email": "media-desk@example.test",
    "description": "Camera and audio equipment",
    "tags": ["media"]
  }'

# 2. Create Camera CAM-014 under profile 1
curl -i -X POST http://localhost:8080/api/listings \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Camera CAM-014",
    "description": "Mirrorless camera kit with battery and bag",
    "tags": ["camera"],
    "ownerId": 1
  }'

# 3. Search by tag (case-insensitive)
curl "http://localhost:8080/api/profiles/search?tag=MeDiA"
curl "http://localhost:8080/api/listings/search?tag=CaMeRa"

# 4. Retrieve listings through owner
curl http://localhost:8080/api/listings/by-owner/1

# 5. PATCH a single field (other fields remain preserved)
curl -X PATCH http://localhost:8080/api/listings/1 \
  -H "Content-Type: application/json" \
  -d '{"description": "Mirrorless camera kit with battery, strap, and bag"}'

# 6. PUT full replacement
curl -X PUT http://localhost:8080/api/profiles/1 \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Media Studio Desk",
    "email": "media-desk@example.test",
    "description": "Camera, audio, and lighting equipment",
    "tags": ["media", "audio"]
  }'
```

## Postman Collection

Import [`postman/campus-equipment-lending.postman_collection.json`](postman/campus-equipment-lending.postman_collection.json) into Postman. It covers all endpoints, the sample walkthrough, partial/full updates, mixed-case and no-match searches, and `400`/`404`/`409` error checks.

## Verification Results

### Automated Tests (`mvn clean test` with JDK 25.0.3 / Spring Boot 4.1.2)

- `CampusEquipmentLendingApiIntegrationTest`: **5 passed, 0 failed, 0 errors**
  - End-to-end sample walkthrough (`Media Lab Lending Desk` + `Camera CAM-014`), DTO field assertions (no entity `owner` leakage), mixed-case tag search, and owner lookup.
  - Empty array responses for lists, non-matching searches, and owners with zero listings.
  - Distinct matching for case-variant duplicate tags and complete-tag matching (substrings return `[]`).
  - `PUT` full replacement (preserving generated IDs, allowing own email with different casing, reassigning owners, rejecting `400`/`404`/`409`).
  - `PATCH` partial updates (preserving omitted fields, rejecting explicit `null` with `400` without mutating persisted data, enforcing `404`/`409`).
  - Error status verification (`400` invalid payloads / blank or missing search tag, `404` missing profile/listing/owner, `409` case-insensitive duplicate email).
- `PersistenceRestartIntegrationTest`: **1 passed, 0 failed, 0 errors**
  - Created profile and listing in a file-backed H2 context, shut down the context, reopened a fresh context against the same database file, and verified all lookups (`findById`, `findAll`, mixed-case `searchByTag`, `findByOwnerId`).
- **Total: `Tests run: 6, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS`)**

### Live Packaged JAR & Hard-Restart Verification

Verified against `target/campus-equipment-lending-0.0.1-SNAPSHOT.jar` running on port `18080`:

- `POST /api/profiles` → `201 Created` (`Media Lab Lending Desk`, `id: 1`)
- `POST /api/listings` → `201 Created` (`Camera CAM-014`, `id: 1`, `ownerId: 1`)
- `GET /api/profiles/search?tag=MeDiA` → `200 OK`
- `GET /api/listings/search?tag=CaMeRa` → `200 OK`
- `GET /api/listings/search?tag=nope` → `200 OK` (`[]`)
- `GET /api/listings/by-owner/1` → `200 OK`
- `GET /api/listings/by-owner/99999` → `404 Not Found`
- `POST /api/profiles` (duplicate email `MEDIA-DESK@EXAMPLE.TEST`) → `409 Conflict`
- `PATCH /api/listings/1` (description only) → `200 OK` (other fields preserved)
- `PATCH /api/listings/1` (`{"name": null}`) → `400 Bad Request`
- `PUT /api/profiles/1` → `200 OK` (`Media Studio Desk`, tags `["media", "audio"]`)
- **After hard process stop and restart against the same `./data/campus-equipment-lending` DB**:
  - `GET /api/profiles/1` → `200 OK` (`Media Studio Desk`, `["audio", "media"]`)
  - `GET /api/listings/1` → `200 OK` (`Camera CAM-014`, `"Mirrorless camera kit updated"`, `ownerId: 1`)
