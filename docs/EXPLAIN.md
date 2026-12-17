# AnnaDaan - explain it in 10 minutes

Read this once, then you can answer almost any question the judges ask.

## 1. The 30-second pitch

> "Every day restaurants, hostels and hotels throw away good food, while NGOs struggle to find food for people in need.
> **AnnaDaan** is a platform that connects them. A donor posts surplus food with quantity, pickup location and an expiry time.
> NGOs see what is available and request it. The donor accepts one NGO, and the food moves through four stages -
> Available, Requested, Accepted, Collected. A live dashboard shows how many servings were really rescued.
> It is built with Spring Boot, Spring Security, Spring Data JPA and MySQL, with every action stored in the database."

## 2. What we built beyond the minimum

| Beyond the problem statement | Why it matters |
|---|---|
| Real login: BCrypt passwords, sessions, DONOR / NGO roles (Spring Security) | Only an NGO can request food, only the donor who owns a donation can accept it - the rules are enforced by the server, not just hidden in the UI |
| Progress tracker per donation | Donor sees Posted -> Requested -> Accepted -> Collected at a glance |
| Several NGOs can compete for the same food | Accepting one automatically rejects the rest; rejecting all reopens the food |
| Expiry handling | Expired food disappears from the list and cannot be requested or accepted; urgency badges ("45 min left - hurry") |
| Leaderboard + live impact counter | Motivates donors and NGOs, uses JPQL aggregate queries |
| Contact details shared only after acceptance | Privacy: an NGO sees the donor's phone number only when the donor agrees |
| Real-time updates (Server-Sent Events, polling fallback) | With many users online every screen updates the moment someone posts, requests, accepts, rejects or collects - and the people concerned get a pop-up |
| Row locking | Two people cannot change the same donation at the same moment |
| 10 integration tests + 22-request Postman collection with negative tests | Proves it works and keeps working |

## 3. The architecture (one picture)

```
Browser (Thymeleaf page + JavaScript fetch)
   |  HTTP + JSON, session cookie
   v
Spring Security filter      -> who are you? (session) what role? (DONOR / NGO)  -> 401 / 403
   v
@RestController             -> maps URL to a Java method, validates the JSON (@Valid)
   v
@Service                    -> business rules (status flow, ownership, expiry)  @Transactional
   v
@Repository (Spring Data JPA / Hibernate)  -> turns Java objects into SQL
   v
MySQL                       -> donors, ngos, donations, collection_requests
```

**Why layers?** Each class has one job. Controllers know HTTP, services know the rules, repositories know the database.
You can change one layer without touching the others.

**IoC / Dependency Injection:** we never write `new DonationService()`. Spring creates the objects (beans) at startup and
hands them over through the constructor marked `@Autowired`: controller needs service, service needs repository.

## 4. Follow ONE request end to end: "Donor posts food"

1. Donor fills the form -> `app.js` sends `POST /api/donations` with a JSON body and the session cookie.
2. **SecurityConfig** (`security/SecurityConfig.java`, method `filterChain`) checks the session: is this a logged-in user with role DONOR? If not -> 401/403.
3. **DonationController.create** (`controller/DonationController.java`) receives the JSON as `DonationRequest`. `@Valid`
   checks quantity >= 1, location not blank, etc. The donor id comes from `@AuthenticationPrincipal` - the login - not from the body, so it cannot be faked.
4. **DonationService.create** (`service/DonationService.java`, line 55) loads the donor, checks the expiry time is in the future,
   builds a `Donation` with status AVAILABLE.
5. **DonationRepository.save** -> Hibernate runs `INSERT INTO donations ...` in MySQL.
6. The saved object is converted to `DonationResponse` (a DTO) and returned as JSON with `201 Created`.
7. The page shows a toast and redraws "My donations".

If anything is wrong, a custom exception (`ConflictException`, `BadRequestException`...) is thrown and
`GlobalExceptionHandler` turns it into a clean JSON error with the right HTTP status.

## 5. The status flow (the core business rule)

```
AVAILABLE --NGO requests--> REQUESTED --donor accepts--> ACCEPTED --donor confirms pickup--> COLLECTED
    ^                           |
    +-------donor rejects-------+   (when no pending request is left)
```

Code: `DonationService.requestCollection` (line 122), `accept` (187), `reject` (212), `collect` (235).
Each method first checks the current status and throws `409 Conflict` if the step is not allowed.
`OPEN = EnumSet.of(AVAILABLE, REQUESTED)` (line 33) is the set of states in which an NGO may still ask for the food.

## 5b. Real time: how do all users see changes instantly?

```
Donor clicks "Accept"                                             NGO's screen
   |                                                                  ^
   v                                                                  | 3. message arrives over the open connection
DonationService.accept()  --1. save to MySQL, commit-->  EventBroadcaster --2. "your request was accepted"-->
```

- Every page opens **one long-lived HTTP connection** (`EventSource` -> `GET /api/events`). That is **Server-Sent Events (SSE)**: the server can send data whenever it wants.
- After the database commit the service calls `EventBroadcaster` (`realtime/EventBroadcaster.java`). It sends a `change` message to everyone
  (the page reloads what it shows) and a `notify` message only to the people concerned (a pop-up).
- Messages are sent **after commit** (`TransactionSynchronization.afterCommit`) so a page that reloads immediately sees the new data.
- A heartbeat every 15 seconds keeps the connection open; a counter shows "Live - N online".
- **Fallback:** some proxies / tunnels buffer streams. If no message arrives within 4 seconds the page polls `/api/events/poll` every 2 seconds instead. Same messages, same history buffer.

**Why SSE and not WebSocket?** We only need server -> browser messages; SSE is plain HTTP, built into browsers, reconnects automatically
and needs no extra library. WebSocket (two-way) would be the choice for chat.
**Why not just refresh every few seconds?** Polling wastes requests when nothing happens and is slow when something does; SSE reacts immediately.

## 6. Where each mandatory technology is used

| Mandatory item | Where to point |
|---|---|
| Core Java: OOP | entities (`model/`), service classes, `record` DTOs, `enum`s, inheritance: custom exceptions extend `RuntimeException`, repositories extend `JpaRepository` |
| Collections | `List` everywhere, `Set`/`EnumSet` for open statuses, `Map` in `SecurityConfig` error JSON, streams in services |
| Exception handling | custom exceptions in `exception/`, one `@RestControllerAdvice` `GlobalExceptionHandler` |
| Spring Boot | `FoodDonationApplication` with `@SpringBootApplication` |
| Spring Core (IoC / DI) | every constructor with `@Autowired` |
| `@Component` | `EventBroadcaster` (pushes live updates to every open page) |
| `@Service` | `DonationService`, `DonorService`, `NgoService`, `AuthService` |
| `@Repository` | `DonationRepository` etc. (interfaces extending `JpaRepository`) |
| `@RestController`, `@GetMapping`, `@PostMapping`, `@PutMapping` | `controller/` package |
| MySQL + Spring Data JPA / Hibernate | `application.properties`, `model/` entities (`@Entity`, `@ManyToOne`), `repository/` |
| Spring Security | `security/` package + `AuthController` + `AuthService` |
| Thymeleaf | `templates/index.html` (served by `PageController`) |
| Postman | `postman/FoodDonation.postman_collection.json` |
| GitHub | the repository link you submit |

## 7. Security in plain words

- **Registration** stores `BCrypt(password)` - a one-way hash with a random salt. Even we cannot read the password back.
- **Login** (`AuthController.login`) checks the password with `passwordEncoder.matches`. On success the user is stored in the
  HTTP session; the browser keeps the `JSESSIONID` cookie, so every next request is recognised.
- **Roles**: `SecurityConfig` lists which URL needs which role. Beyond that, `DonationService.assertOwner` checks that the donor
  changing a donation is its owner (`assertOwner`, line 290).
- We disabled CSRF because this is a JSON API used by our own page (modern browsers treat a cookie without a SameSite attribute as Lax). In production we would enable CSRF tokens and set `server.servlet.session.cookie.same-site` explicitly.

## 8. Database design

```
donors 1---* donations *---1 ngos (accepted_ngo_id)
donations 1---* collection_requests *---1 ngos
```

- `donations.status` is stored as text (`@Enumerated(EnumType.STRING)`) so the table is readable and safe against re-ordering the enum.
- Unique keys: donor email, NGO email, NGO registration number.
- `collection_requests` is the history of who asked and what the donor answered; it is what lets several NGOs compete.
- **Concurrency**: `DonationRepository.findByIdForUpdate` uses `@Lock(PESSIMISTIC_WRITE)` (= `SELECT ... FOR UPDATE`). Two NGOs requesting, or
  a donor accepting at the same time, are processed one after the other.

## 9. Suggested split for the 5 team members

(All five must take part - each person should be able to demo and explain their part.)

| Member | Owns | Be ready to explain |
|---|---|---|
| Arth Jain | Entities, MySQL schema, repositories, project setup | tables, relations, JPA annotations, `application.properties`, `demo-queries.sql` |
| Vransh Sharma | Services: donation life cycle | status flow, expiry rule, locking, `@Transactional` |
| Nikhil Ughade | Controllers, DTOs, validation, exception handler, Postman | REST design, status codes, `@Valid`, the Postman collection |
| Adivya Singh Thakur | Spring Security + login + real-time (`realtime/`) | BCrypt, sessions, roles, 401 vs 403, Server-Sent Events |
| Soumya Raghuwanshi | Front end, README, presentation | the page, the demo, documentation |

A full viva question bank, presentation script and live-change drills are in **docs/VIVA-PREP.md**.

## 10. Likely questions and good answers

**What is Spring Boot and why use it?** It auto-configures Spring: embedded Tomcat, JSON, database connection - so we write
business code, not setup. One `mvn spring-boot:run` starts everything.

**What is Dependency Injection?** Objects get their dependencies from outside instead of creating them. Spring builds the
objects and injects them through constructors, which makes classes loosely coupled and easy to test.

**Difference between `@Component`, `@Service`, `@Repository`, `@Controller`?** All are beans. `@Service` marks business logic,
`@Repository` marks data access (and translates database exceptions), `@RestController` marks web endpoints. They exist for clarity.

**What does `@Transactional` do?** The method runs in one database transaction: all changes commit together or all roll back.
Accepting a request updates several rows (this request, the other requests, the donation), so it must be atomic.

**What is JPA vs Hibernate?** JPA is the standard (interfaces and annotations); Hibernate is the implementation that generates SQL.

**What is a DTO and why use it?** A small object for the API. We never expose entities directly - e.g. the password hash is
not in any response and phone numbers appear only after acceptance.

**How do you stop two NGOs getting the same food?** Only one request can be ACCEPTED; accepting rejects the others; the donation
row is locked during the change, and status checks make a second accept fail with 409.

**How are passwords protected?** BCrypt with salt; we store only the hash. Login compares with `matches`.

**401 vs 403?** 401 = we do not know who you are (not logged in). 403 = we know you, but your role/ownership does not allow it.

**GET vs POST vs PUT?** GET reads, POST creates, PUT updates. We use PUT for status changes.

**How do you handle errors?** Custom exceptions + one `@RestControllerAdvice`, so every error is JSON with the right HTTP status.

**How did you test?** 10 integration tests against a real in-memory database (`mvn test`), including one that opens real live connections for a visitor, a donor and an NGO and checks who receives which message, the Postman collection
(22 requests with assertions), and manual demo. Tests log in with real passwords.

**Why session login and not JWT?** Simpler and safe for a browser app: the server keeps the session, the cookie is HttpOnly.
JWT would suit mobile apps or many servers.

**How do users see updates without refreshing?** Server-Sent Events: each page keeps one connection open and the server pushes a message after every change; the page refreshes the part it shows. If a proxy blocks streams it falls back to polling every 2 seconds.

**What if two users act at the same moment?** The donation row is locked during a change and the status is re-checked, so one action wins and the other gets a clear 409 error; both screens then show the final state.

**What if food expires while NGOs are looking?** `available()` only returns food with `expiryTime > now`, and request / accept re-check expiry.

**What would you add next?** SMS / email alerts, map and distance to the pickup place, automatic matching of the nearest NGO,
photos of the food, admin verification of NGOs, Docker deployment.

**Is the data really in MySQL?** Yes - run `database/demo-queries.sql` in Workbench during the demo.

## 11. Demo checklist (do this before presenting)

- [ ] MySQL is running and `application.properties` has the right password
- [ ] `mvn spring-boot:run`, open http://localhost:8080 (stop any other app using port 8080)
- [ ] Browser zoom 100%, two browser windows ready: one logged in as donor, one (private window) as NGO
- [ ] Postman collection imported, `baseUrl` correct
- [ ] MySQL Workbench open with `demo-queries.sql`
- [ ] Presentation open, screenshots included
- [ ] Everyone knows which part they explain
