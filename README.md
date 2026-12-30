# Campus Equipment Lending

Spring Boot Lab 03 REST API extending Lab 02 with Jakarta Bean Validation, database-level pagination, custom domain exceptions, and centralized error handling for campus lending desks (`LendingDeskProfile`) and equipment units (`EquipmentItem`).

## Architecture & Packages

Base package: `edu.sst.campusequipmentlending`  
Entry point: `CampusEquipmentLendingApplication`

| Layer | Package | Classes |
|---|---|---|
| Entity | `entity` | `LendingDeskProfile`, `EquipmentItem` |
| Repository | `repository` | `LendingDeskProfileRepository`, `EquipmentItemRepository` |
| DTO | `dto` | `LendingDeskProfile{CreateRequest,ReplaceRequest,PatchRequest,Response,PageResponse}`, `EquipmentItem{CreateRequest,ReplaceRequest,PatchRequest,Response,PageResponse}`, `ErrorResponse` |
| Validation | `validation` | `TrimmedSize`, `TrimmedSizeValidator` |
| Exception | `exception` | `LendingDeskProfileNotFoundException`, `EquipmentItemNotFoundException`, `DuplicateLendingDeskProfileEmailException`, `InvalidRequestException`, `GlobalExceptionHandler` |
| Service | `service` | `LendingDeskProfileService`, `EquipmentItemService` |
| Controller | `controller` | `LendingDeskProfileController`, `EquipmentItemController` |

## Prerequisites

- Java 17 or newer (verified with JDK 25.0.3)
- Maven 3.9+
- Optional: Docker Desktop (only if running PostgreSQL instead of the default file-backed H2 database)

## Setup & Database Configuration

### Default: Persistent File-Backed H2 (Zero Setup)

`src/main/resources/application.properties` configures a file-backed H2 database under `./data/campus-equipment-lending`:

```properties
spring.datasource.url=${SPRING_DATASOURCE_URL:jdbc:h2:file:./data/campus-equipment-lending;DB_CLOSE_DELAY=-1;WRITE_DELAY=0}
spring.jpa.hibernate.ddl-auto=${SPRING_JPA_HIBERNATE_DDL_AUTO:update}
```

`WRITE_DELAY=0` flushes every commit directly to disk so records survive both clean and abrupt restarts.

### Optional: PostgreSQL

```bash
docker compose up -d
mvn spring-boot:run -Dspring-boot.run.profiles=postgres
```

## Running & Testing

```bash
# Run automated integration, restart-persistence, and catchAll tests
mvn clean test

# Start the application on http://localhost:8080
mvn spring-boot:run

# Package and run the JAR
mvn package -DskipTests
java -jar target/campus-equipment-lending-0.0.1-SNAPSHOT.jar
```

## Validation Rules (Lab 03)

All request bodies (`@Valid`), path variables (`@Positive`), and query parameters (`@NotBlank`, `@TrimmedSize`, `@Min`, `@Max`) are validated before any data changes. Invalid requests return `400 Bad Request`.

| Field | Rule |
|---|---|
| Desk name / asset name | Required, nonblank, **2 to 100** characters after trimming |
| Contact email | Required, valid email format, at most **254** characters |
| Equipment summary / description | Required, nonblank, **5 to 1000** characters after trimming |
| Tags | Array required on POST/PUT; **0 to 10** tags, each nonblank and **1 to 40** characters after trimming |
| Owner ID | Required on listing POST/PUT, positive integer (`>= 1`) |
| Path IDs (`id`, `ownerId`) | Positive integer (`>= 1`) |
| Search `tag` query param | Required, nonblank, **1 to 40** characters after trimming |
| Paging (`page`, `size`) | `page` default `0` (`>= 0`); `size` default `10` (`1` to `100`) |

### PATCH Semantics
- **Omitted fields** are preserved unchanged.
- **Empty body `{}`** is a valid `200 OK` no-op.
- **Explicit `null`** for any field is rejected with `400 Bad Request` and leaves stored data untouched.
- **`"tags": []`** is allowed and clears all tags on the record.

## Pagination Contract

All five collection endpoints return `LendingDeskProfilePageResponse` or `EquipmentItemPageResponse`, paginated in the database via Spring Data `Pageable` and sorted by `id` ascending:

```json
{
  "content": [],
  "page": 0,
  "size": 10,
  "totalElements": 0,
  "totalPages": 0,
  "first": true,
  "last": true
}
```

- When there are **no matches**, `content` is `[]`, `totalElements` is `0`, `totalPages` is `0`, and both `first` and `last` are `true`.
- For an **out-of-range page** when matches exist, `200 OK` is returned with `content: []`, accurate `totalElements`/`totalPages`, `first: false`, and `last: true`.
- Single-record GET, POST, PUT, and PATCH responses remain flat resource DTOs (`LendingDeskProfileResponse`, `EquipmentItemResponse`).

## Endpoints

### Lending Desk Profiles (`/api/profiles`)

| Method | Path | Method Name | Return Type | Status |
|---|---|---|---|---|
| `POST` | `/api/profiles` | `create` | `LendingDeskProfileResponse` | `201` |
| `GET` | `/api/profiles?page=0&size=10` | `findAll` | `LendingDeskProfilePageResponse` | `200` |
| `GET` | `/api/profiles/{id}` | `findById` | `LendingDeskProfileResponse` | `200` |
| `PUT` | `/api/profiles/{id}` | `replace` | `LendingDeskProfileResponse` | `200` |
| `PATCH` | `/api/profiles/{id}` | `patch` | `LendingDeskProfileResponse` | `200` |
| `GET` | `/api/profiles/search?tag={tag}&page=0&size=10` | `searchByTag` | `LendingDeskProfilePageResponse` | `200` |

### Equipment Items (`/api/listings`)

| Method | Path | Method Name | Return Type | Status |
|---|---|---|---|---|
| `POST` | `/api/listings` | `create` | `EquipmentItemResponse` | `201` |
| `GET` | `/api/listings?page=0&size=10` | `findAll` | `EquipmentItemPageResponse` | `200` |
| `GET` | `/api/listings/{id}` | `findById` | `EquipmentItemResponse` | `200` |
| `PUT` | `/api/listings/{id}` | `replace` | `EquipmentItemResponse` | `200` |
| `PATCH` | `/api/listings/{id}` | `patch` | `EquipmentItemResponse` | `200` |
| `GET` | `/api/listings/search?tag={tag}&page=0&size=10` | `searchByTag` | `EquipmentItemPageResponse` | `200` |
| `GET` | `/api/listings/by-owner/{ownerId}?page=0&size=10` | `findByOwnerId` | `EquipmentItemPageResponse` | `200` |

## Centralized Error Handling

`GlobalExceptionHandler` (`@RestControllerAdvice`) returns `ErrorResponse` for every error:

```json
{
  "status": 400,
  "message": "Validation failed",
  "path": "/api/profiles",
  "errors": {
    "name": "name must be between 2 and 100 characters"
  }
}
```

| Handler Method | Exception(s) | HTTP Status |
|---|---|---|
| `handleLendingDeskProfileNotFound` | `LendingDeskProfileNotFoundException` | `404` |
| `handleEquipmentItemNotFound` | `EquipmentItemNotFoundException` | `404` |
| `handleDuplicateLendingDeskProfileEmail` | `DuplicateLendingDeskProfileEmailException` | `409` |
| `handleInvalidRequest` | `InvalidRequestException` | `400` |
| `handleBodyValidation` | `MethodArgumentNotValidException` | `400` |
| `handleParameterValidation` | `ConstraintViolationException`, `HandlerMethodValidationException` | `400` |
| `handleMalformedRequest` | `HttpMessageNotReadableException`, `MethodArgumentTypeMismatchException`, `MissingServletRequestParameterException`, `MissingPathVariableException` | `400` |
| `handleFrameworkHttpErrors` | `405`, `415`, `406`, `404` framework HTTP errors | Preserved |
| `catchAll` | `Exception` (logs cause server-side; returns `"Internal server error"` with `{}`) | `500` |

## Postman Collection

Import [`postman/campus-equipment-lending.postman_collection.json`](postman/campus-equipment-lending.postman_collection.json) into Postman. It covers all Lab 02/03 endpoints, pagination parameters, PATCH `{}` no-op and `[]` tag clearing, validation boundary failures, malformed requests, `404`, `409`, `405`, and `415` responses.

## Verification Results

### Automated Tests (`mvn clean test` with JDK 25.0.3 / Spring Boot 4.1.2)

- `CampusEquipmentLendingApiIntegrationTest`: **5 passed, 0 failed, 0 errors**
  - End-to-end sample walkthrough with paginated assertions (`content`, `page`, `size`, `totalElements`, `totalPages`, `first`, `last`) including `camera` / `CaMeRa` search and owner lookup.
  - All 5 paginated routes: default paging, multi-page slicing sorted by `id` ascending, distinct tag counts, complete-tag matching, empty result metadata (`totalPages=0`, `first=true`, `last=true`), and out-of-range page (`content=[]`, accurate totals, `first=false`, `last=true`).
  - Body validation boundaries & trimming on POST/PUT/PATCH (`name` 2..100, `email` <=254, `description` 5..1000, `tags` 0..10 and 1..40 each, `ownerId > 0`).
  - `PATCH` empty `{}` no-op (`200`), `{"tags": []}` clearing (`200`), explicit `null` rejection (`400` leaving stored data unchanged), `PUT` full replace (`200`), and duplicate email (`409`).
  - Parameter validation (`id <= 0`, `ownerId <= 0`, `page < 0`, `size` out of `1..100`, missing/blank/overlong `tag`), malformed JSON (`400`), wrong parameter types (`400`), missing resources including unknown `ownerId` (`404`), and preserved framework HTTP errors (`405`, `415`).
- `GlobalExceptionHandlerCatchAllTest`: **1 passed, 0 failed, 0 errors**
  - Simulates an unexpected `RuntimeException` via `@WebMvcTest` + `@MockitoBean` and asserts safe `500` `ErrorResponse` (`message: "Internal server error"`, `errors: {}`, no leaked internal message).
- `PersistenceRestartIntegrationTest`: **1 passed, 0 failed, 0 errors**
  - Verifies profile, listing, pagination metadata, mixed-case tag search, and owner lookup survive a full application context restart on file-backed H2.
- **Total: `Tests run: 7, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS`)**

### Live Packaged JAR Verification

Verified against `target/campus-equipment-lending-0.0.1-SNAPSHOT.jar` on port `18080`:

- `GET /api/profiles` (empty) → `200` (`totalElements: 0, totalPages: 0, first: true, last: true`)
- `POST /api/profiles` (`Media Lab Lending Desk`) → `201`
- `POST /api/listings` (`Camera CAM-014`) → `201`
- `GET /api/listings/search?tag=camera&page=0&size=5` → `200` (1 result, `totalPages: 1`)
- `GET /api/listings/by-owner/99999` → `404` (`ErrorResponse`)
- `POST /api/profiles` (short name/desc, bad email, blank tag) → `400` (`errors` map with field details)
- `POST /api/profiles` (duplicate email, uppercase) → `409`
- `GET /api/profiles/0`, `?page=-1`, missing `tag`, non-numeric `ownerId` → `400` (`ErrorResponse` with parameter error)
- `PATCH {}` no-op → `200`; `PATCH {"name": null}` → `400`; `PATCH {"tags": []}` → `200` (tags cleared)
- `DELETE /api/profiles/1` → `405`; `POST` with `text/plain` → `415`
- **After hard process stop & restart against `./data/campus-equipment-lending`**: both profile `1` and listing `1` (with cleared tags `[]`) returned identically.
