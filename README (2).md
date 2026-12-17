# AnnaDaan - Smart Food Waste Management & Donation System

**LNCT x HCL Training Mini Hackathon (17-18 December 2026) - Problem Statement 4**

Restaurants, hostels, hotels and event organizers throw away good food every day while NGOs look for food to
distribute. AnnaDaan connects them: donors post surplus food (quantity, type, pickup location, expiry time), NGOs
see what is available and request collection, the donor accepts one NGO, and the donation moves through
`AVAILABLE -> REQUESTED -> ACCEPTED -> COLLECTED`. A live dashboard shows total donations, collected quantity and
a leaderboard.

> New to the code? Read **[docs/EXPLAIN.md](docs/EXPLAIN.md)** - architecture, one request followed end to end,
> where each mandatory technology is used, and likely viva questions with answers.

## Requirements checklist (from the problem statement PDF)

| Requirement | Where it is done |
|---|---|
| Donor registration | `POST /api/donors` |
| NGO registration | `POST /api/ngos` |
| Donors post surplus food | `POST /api/donations` (logged-in donor) |
| Quantity, type, pickup location, expiry time | fields of `Donation`, validated in `DonationRequest` |
| NGOs view available donations | `GET /api/donations/available` (open and not expired) |
| NGOs request collection | `POST /api/donations/{id}/request` (logged-in NGO) |
| Donor accepts or rejects requests | `PUT /api/donations/{id}/status` and `PUT /api/requests/{id}/accept|reject` |
| Status: Available, Requested, Accepted, Collected | `DonationStatus` enum, flow enforced in `DonationService` |
| Total donations and collected quantity | `GET /api/donations/statistics` + Impact page |
| Java core (OOP, collections, exceptions) | entities/records, `List`/`Set`/`EnumSet`/streams, custom exceptions + `@RestControllerAdvice` |
| Spring Boot, IoC / DI | constructor injection with `@Autowired` everywhere |
| `@Component @Service @Repository @Autowired` | `EventBroadcaster` (@Component), `*Service`, `*Repository`, all constructors |
| `@RestController @GetMapping @PostMapping @PutMapping` | `controller/` package |
| MySQL + Spring Data JPA / Hibernate | `application.properties`, `repository/`, `database/schema.sql` |
| Thymeleaf front end | `templates/index.html` + `static/js/app.js` |
| Spring Security authentication | `security/` package: BCrypt passwords, sessions, DONOR / NGO roles |
| Postman | `postman/FoodDonation.postman_collection.json` (22 requests with tests) |
| Several users at the same time | **real-time updates**: every screen updates instantly when anyone posts, requests, accepts, rejects or collects (`realtime/` package) |
| Min. 5 working REST APIs | 20 endpoints |
| MVP with real database operations | every action reads / writes MySQL; `database/demo-queries.sql` proves it |

## Tech stack

Java 17+ | Spring Boot 3.5 | Spring Web, Data JPA (Hibernate), Validation, Security, Thymeleaf | MySQL 8 | JUnit 5 + MockMvc | Postman

## Project structure

```
src/main/java/com/lnct/food
  controller/   REST controllers (+ PageController for the Thymeleaf page, AuthController for login)
  service/      business rules (DonationService is the heart of the app)
  repository/   Spring Data JPA repositories (derived queries + JPQL)
  model/        JPA entities: Donor, Ngo, Donation, CollectionRequest (+ enums)
  dto/          request / response records with validation annotations
  security/     SecurityConfig (who may call what), AppUser (the logged-in user), Role
  exception/    custom exceptions + one handler that turns them into clean JSON errors
  realtime/     EventBroadcaster: live updates to every open page (Server-Sent Events + polling fallback)
src/main/resources/templates/index.html   the page
src/main/resources/static/{css,js}        styling and front-end logic (fetch calls to the REST API)
database/schema.sql, database/demo-queries.sql
postman/FoodDonation.postman_collection.json
docs/EXPLAIN.md
```

## Setup

**Prerequisites:** JDK 17 or newer, Maven 3.9+, MySQL 8 on `localhost:3306`.

1. Create the database (or let the app do it - the JDBC URL has `createDatabaseIfNotExist=true`):
   ```
   mysql -u root -p < database/schema.sql
   ```
2. Put your MySQL password in `src/main/resources/application.properties`, or set environment variables:
   ```
   # PowerShell
   $env:DB_USER="root"; $env:DB_PASSWORD="your-password"
   ```
3. Run:
   ```
   mvn spring-boot:run
   ```
4. Open **http://localhost:8080** (the database starts empty, register your own donor and NGO).

Port 8080 busy? `mvn spring-boot:run "-Dspring-boot.run.arguments=--server.port=8081"`

**No MySQL handy?** Same code on an in-memory database (data is lost on restart):
```
mvn spring-boot:run "-Dspring-boot.run.profiles=h2"
```

**Automated tests** (in-memory database, no MySQL needed): `mvn test` - 10 integration tests: registration, login, roles,
the full request -> accept -> collect flow, status rules, ownership, the leaderboard and the real-time messages (with real HTTP connections).

### Starting data

The database starts **empty** - nothing is pre-loaded. Register your own donors and NGOs on the **I am a Donor** /
**I am an NGO** tabs (passwords are stored as BCrypt hashes).

## Demo script (5 minutes)

1. **Impact** tab: live totals, status bar, leaderboard.
2. **I am a Donor** -> register a donor (e.g. your hostel mess) -> post a donation -> see it with its progress tracker.
3. In a second browser (or private window) **I am an NGO** -> register an NGO -> the new food is already there, with an urgency badge -> *Request collection*. Register a second NGO and request the same food to show the competition.
4. Back as the donor: two NGOs are asking -> *Accept* one (the other is rejected automatically, the NGO's phone number appears) -> *Mark collected*.
5. **Impact** tab: the counter went up and the leaderboard has a winner.
6. Run `database/demo-queries.sql` in MySQL Workbench to show the rows behind it.
7. **How it works** tab: lifecycle and architecture for the explanation part.

## REST API

Base URL `http://localhost:8080`, JSON bodies. Login uses a session cookie (`JSESSIONID`), Postman keeps it automatically.
Errors look like `{"status":409,"error":"Conflict","message":"...","fieldErrors":{...}}`.

| Method | Endpoint | Who | Purpose |
|---|---|---|---|
| POST | `/api/donors` | public | Register a donor |
| POST | `/api/ngos` | public | Register an NGO |
| POST | `/api/auth/login` | public | Log in (`role`, `email`, `password`) |
| POST | `/api/auth/logout` | any | Log out |
| GET | `/api/auth/me` | any | Who is logged in (empty if nobody) |
| POST | `/api/donations` | DONOR | Post surplus food |
| GET | `/api/donations/available` | public | Open, non-expired donations |
| POST | `/api/donations/{id}/request` | NGO | Request collection |
| PUT | `/api/donations/{id}/status` | DONOR (owner) | Accept / reject / mark collected |
| GET | `/api/donations/statistics` | public | Totals and collected quantity |
| GET | `/api/donations/leaderboard` | public | Top donors and NGOs |
| GET | `/api/events` | public | Live stream (Server-Sent Events) of changes and personal notifications |
| GET | `/api/events/poll?after=&cid=` | public | Same messages by polling (automatic fallback) |
| GET | `/api/donations?status=` | public | All donations, optional filter |
| GET | `/api/donations/{id}` | public | One donation |
| GET | `/api/donations/{id}/requests` | DONOR (owner) | Who asked for this food |
| PUT | `/api/requests/{id}/accept`, `/reject` | DONOR (owner) | Respond to one request |
| GET | `/api/donors/{id}/donations` | DONOR (self) | My donations |
| GET | `/api/ngos/{id}/requests` | NGO (self) | My requests and their outcome |

### Request bodies

```jsonc
// POST /api/donors
{ "name": "Spice Garden", "donorType": "RESTAURANT", "email": "a@b.com", "password": "secret123",
  "phone": "9876543210", "address": "MP Nagar, Bhopal" }      // donorType: RESTAURANT|HOSTEL|HOTEL|EVENT_ORGANIZER|OTHER
// POST /api/ngos
{ "name": "Roti Bank", "registrationNumber": "MP/NGO/2019/0142", "email": "n@b.com", "password": "secret123",
  "phone": "9123456780", "address": "Arera Colony" }
// POST /api/auth/login
{ "role": "DONOR", "email": "a@b.com", "password": "secret123" }
// POST /api/donations   (donor comes from the login, not from the body)
{ "foodType": "Cooked meals", "description": "Rice, dal, sabzi", "quantity": 50,
  "pickupLocation": "MP Nagar Zone 1", "expiryTime": "2026-12-17T22:30:00" }
// POST /api/donations/{id}/request
{ "message": "We can collect in 30 minutes" }
// PUT /api/donations/{id}/status
{ "status": "ACCEPTED", "requestId": 7 }     // accept this NGO, the other pending ones are rejected
{ "status": "AVAILABLE" }                    // reject pending requests, food is open again
{ "status": "COLLECTED" }                    // pickup done
```

### Business rules enforced

- Email (donor / NGO) and NGO registration number are unique -> `409`.
- Phone = 10 digits, password >= 6 characters, quantity >= 1, expiry in the future -> `400`.
- Not logged in -> `401`. Wrong role (e.g. an NGO posting food) -> `403`. Someone else's donation -> `403`.
- Status flow is enforced; skipping a step gives `409`. An expired donation cannot be requested or accepted.
- An NGO cannot send two pending requests for the same donation.
- Accepting one request rejects the others; rejecting the last pending request reopens the food.
- The donation row is locked (`PESSIMISTIC_WRITE`) while its status changes, so two actions cannot race.
- Phone numbers of donor and NGO are shared only after the donor accepts.

## Real-time updates

Several people use the platform at once, so nobody has to press refresh:

| What happens | Who sees it instantly |
|---|---|
| A donor posts food | every open page refreshes; every logged-in NGO gets a pop-up "New food available..." |
| An NGO requests food | the donor gets "Roti Bank requested your Veg Biryani" and the request appears under the donation |
| The donor accepts one NGO | the accepted NGO is told (and sees the donor's phone), the other NGOs are told they were not chosen |
| The donor rejects a request | that NGO is told; if nobody is waiting the food shows as available again for everyone |
| Pickup is confirmed | the NGO is told, the Impact counter and leaderboard update on every screen |
| Someone registers / logs in | the "Live - N online" badge in the header |

How it works: each page opens one **Server-Sent Events** connection to `GET /api/events` (`EventBroadcaster`).
When a service changes data, it calls the broadcaster **after the database transaction has committed**; the broadcaster
writes a small message to the connections it is meant for. `change` messages go to everybody (just a type and an id, no personal data),
`notify` messages only to the people concerned (the server knows who is logged in because of the session).
Some proxies and tunnels (for example Cloudflare quick tunnels or strict college networks) buffer streams, so the page
switches to **polling** `/api/events/poll` every 2 seconds if no message arrives within 4 seconds. Both paths deliver the
same messages from the same history. It needs no extra libraries and works in every browser. Limit: connections live in the
memory of one server instance; for several servers you would put Redis or a message broker in the middle.

## Database

`donors`, `ngos`, `donations`, `collection_requests` - see `database/schema.sql`.
```
donors 1---* donations *---1 ngos (accepted_ngo_id)
donations 1---* collection_requests *---1 ngos
```

## Testing with Postman

Import `postman/FoodDonation.postman_collection.json`, start the app, set the `baseUrl` collection variable if you
use another port, then run the collection in order (Collection Runner). It registers a donor and an NGO, logs in as each,
posts food, requests, accepts, collects, checks statistics and the leaderboard, and ends with negative tests (expired
food -> 400, no login -> 401, wrong password -> 401, wrong role -> 403). Test scripts store the ids automatically.

## Team

**Team 7**

| Member | Part |
|---|---|
| Arth Jain | Project setup and database (schema, entities, repositories) |
| Vransh Sharma | Services and business rules |
| Nikhil Ughade | REST controllers, validation and Postman collection |
| Adivya Singh Thakur | Spring Security login and real-time updates |
| Soumya Raghuwanshi | Front end, documentation and presentation |
