# Car Park API

A small in-memory car park management API: park a vehicle, see how full the car park is, and bill a
vehicle when it leaves.

Java 25 · Spring Boot 4.2 · Gradle

## Run it

You need a JDK (17 or newer) on your `PATH` to start Gradle, and an internet connection for the
first build. You do **not** need Java 25 installed: if it is missing, Gradle downloads a JDK 25 for
this project automatically (into `~/.gradle/jdks`).

```bash
./gradlew bootRun
```

The API is then on `http://localhost:8080`.

```bash
./gradlew test
```

runs the tests (report: `build/reports/tests/test/index.html`).

### Try it

```bash
curl localhost:8080/parking

curl -X POST localhost:8080/parking \
  -H 'Content-Type: application/json' \
  -d '{"vehicleReg": "AB12 CDE", "vehicleType": 2}'

curl -X POST localhost:8080/parking/bill \
  -H 'Content-Type: application/json' \
  -d '{"vehicleReg": "AB12 CDE"}'
```

### Configuration

| Property | Default | Meaning |
|---|---|---|
| `carpark.capacity` | `100` | Total number of spaces. Must be at least 1. |
| `server.port` | `8080` | Standard Spring Boot port setting. |

Set them in `src/main/resources/application.properties` or on the command line:

```bash
./gradlew bootRun --args='--carpark.capacity=20 --server.port=9090'
```

## API

| Endpoint | Request body | Success | Response body |
|---|---|---|---|
| `GET /parking` | – | `200` | `{"availableSpaces": 99, "occupiedSpaces": 1}` |
| `POST /parking` | `{"vehicleReg": "AB12CDE", "vehicleType": 2}` | `201` | `{"vehicleReg": "AB12CDE", "spaceNumber": 1, "timeIn": "2026-01-01T10:00:00Z"}` |
| `POST /parking/bill` | `{"vehicleReg": "AB12CDE"}` | `200` | `{"vehicleReg": "AB12CDE", "vehicleCharge": 4.40, "timeIn": "2026-01-01T10:00:00Z", "timeOut": "2026-01-01T10:12:59Z"}` |

`vehicleType` is `1` (small, £0.10/min), `2` (medium, £0.20/min) or `3` (large, £0.40/min).
Times are ISO-8601 in UTC. `vehicleCharge` is in pounds.

Rejected requests come back as [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) problem details
(`application/problem+json`), for example
`{"title": "Conflict", "status": 409, "detail": "The car park is full"}`.

| Situation | Status |
|---|---|
| Missing or blank `vehicleReg`, missing `vehicleType`, `vehicleType` not 1/2/3, malformed JSON | `400` |
| A value of the wrong JSON type, e.g. `"vehicleType": "2"` or `2.7` (nothing is converted) | `400` |
| Billing a vehicle that is not parked | `404` |
| Wrong HTTP method on a known path | `405` |
| Parking a vehicle that is already parked | `409` |
| Parking when the car park is full | `409` |
| Request body that is not `application/json` | `415` |

## How the code is organised

```
src/main/java/io/github/dimakrivolap/carpark
├── api        HTTP only: controller, request/response records, error mapping
├── service    ParkingService – the use cases; joins clock + car park + pricing
├── domain     Plain Java, no Spring:
│              CarPark          the in-memory state and its rules (thread-safe)
│              ChargeCalculator the pricing rule (a pure function)
│              VehicleType      codes and rates
└── config     Bean wiring; reads the carpark.capacity property
```

Where to make common changes:

- **Pricing rule or rounding** → `ChargeCalculator` (and `ChargeCalculatorTest`, a table of cases).
- **A new vehicle type or rate** → one constant in `VehicleType`.
- **How spaces are chosen, or what counts as the same vehicle** → `CarPark`.
- **A new error or status code** → `ApiExceptionHandler`.
- **A new endpoint** → `ParkingController` + a method on `ParkingService`.

Tests are at three levels: the pricing rule and vehicle types as plain unit tests, `CarPark`
including two concurrency tests, and `ParkingApiTest`, which drives the real application through
MockMvc with a controllable clock and checks the exact JSON.

## Assumptions

1. **Charging.** A vehicle pays for each *whole* minute parked; a part-minute is free. The extra £1
   is added for each *completed* five minutes. So a medium car parked for 12 min 59 s pays
   12 × £0.20 + 2 × £1 = **£4.40**, and leaving within the first minute is free.
2. **`POST /parking` response includes `spaceNumber`.** The brief's description says the endpoint
   returns the vehicle "and its space number", but the JSON schema shows only `vehicleReg` and
   `timeIn`. I added the allocated space as an extra `spaceNumber` field (the name is my choice);
   the two documented fields are unchanged. Spaces are numbered from 1, the lowest-numbered free
   space is used first, and freed spaces are reused.
3. **Capacity** is not given in the brief, so it is configurable and defaults to 100.
4. **Any vehicle fits any space.** Vehicle type only affects the price.
5. **Registrations** are compared ignoring case and whitespace: `ab12 cde` and `AB12CDE` are the
   same vehicle. Responses return the normalised form (`AB12CDE`). No format is enforced beyond
   "not blank", since formats differ by country.
6. **A vehicle can only be parked once** at a time; a second attempt is a `409`, not a second space.
7. **Status codes.** `201` for parking (something was created), `200` for the bill, `409` for a full
   car park (the request is valid, the current state prevents it).
8. **One car park, one process.** State lives in memory and is lost on restart, as the brief asks.
9. **A vehicle can always leave.** If the system clock is moved back during a stay, so the stay
   appears to end before it began, the charge is £0.00 rather than an error.

## Questions I would have asked

- Is a started minute charged, or only a completed one? Same question for the five-minute charge.
- What should the space-number field in the `POST /parking` response be called? (The description
  asks for it, the schema does not name it; I used `spaceNumber`.)
- How many spaces are there? Are spaces sized (can a large car use any space)?
- What should happen when the car park is full, or when the same registration arrives twice?
- Should `vehicleCharge` be a JSON number (as implemented) or a string, given it is money?
- Is there a maximum stay or a daily cap on the charge?

## Trade-offs

- **One lock around the car park, rather than concurrent collections.** Each operation has to check
  and change two structures together (free spaces and parked vehicles). One `synchronized` section
  makes that obviously correct and easy to reason about. The cost is that requests queue briefly
  behind each other, which does not matter for operations that take microseconds. It only protects
  a single process: running several instances would need shared state.
- **Money as integer pence / `BigDecimal`, not `double`.** The brief types the charge as a double;
  it is still serialised as a JSON number, but calculated without floating-point error and always
  with two decimals (`4.40`).
- **Framework-free domain.** `CarPark`, `ChargeCalculator` and `VehicleType` do not depend on
  Spring, so they are tested as plain objects in milliseconds. The cost is a small config class to
  wire them.
- **Injected `Clock`.** Slightly more wiring, but time-based behaviour is tested exactly instead of
  with sleeps.
- **A fresh application context per API test.** Slower than sharing one (the whole suite still runs
  in a few seconds), but each test starts with an empty car park without adding a "reset" method to
  production code.
- **Gradle toolchain instead of requiring Java 25 up front.** One command works on any machine with
  a recent JDK; the price is a one-off JDK download on the first build.
- **Normalised registration in responses.** Clients get back `AB12CDE` even if they sent
  `ab12 cde`. Consistent, but not an echo of the input.

## What I would do next

Deliberately left out to keep to the brief:

- Agree the open questions above, especially the rounding rule, and add a maximum-stay rule.
- Add `GET /parking/{vehicleReg}` to look a parked vehicle and its space up.
- Persistence and a shared store so the service can restart and scale beyond one instance.
- OpenAPI description, Dockerfile, CI pipeline, request logging and metrics.
- Authentication, if this were exposed beyond a trusted network.

## AI use

The brief asks candidates not to use AI coding assistants. I did: this solution was written with
Claude Code (an AI coding assistant), working from the brief. The decisions on the ambiguous points
listed under *Assumptions* (the charging interpretation and the response shape) were mine. I am
stating this so the submission is assessed for what it is.
